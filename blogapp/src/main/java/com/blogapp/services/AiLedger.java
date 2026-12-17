package com.blogapp.services;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

@Service
@RequiredArgsConstructor
public class AiLedger {
    private final JdbcTemplate db;
    private final AiSettings settings;

    public record Entry(UUID requestId, String operation, String state, Instant createdAt,
                        int tokens, BigDecimal estimatedUsd) {}
    public record Reservation(boolean fresh, String result) {}

    private static String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Transactional(readOnly = true)
    public int remaining(int user) {
        int used = db.queryForObject("""
                select count(*) from ai_requests where user_id=?
                and created_at >= date_trunc('day', now(), 'UTC')
                """, Integer.class, user);
        return Math.max(0, settings.limitFor(user)-used);
    }

    @Transactional(readOnly = true)
    public List<Entry> recent(int user) {
        return db.query("""
                select request_id,operation,state,created_at,tokens,estimated_usd from ai_requests
                where user_id=? order by created_at desc limit 20
                """, (r,n) -> new Entry(r.getObject(1,UUID.class), r.getString(2), r.getString(3),
                r.getTimestamp(4).toInstant(),r.getInt(5),r.getBigDecimal(6)), user);
    }

    // Serialize only the short reservation transaction. Never hold a lock during model calls.
    @Transactional
    public Reservation reserve(int user, UUID id, String operation, String input) {
        db.queryForObject("select id from users where id=? for update", Integer.class, user);
        String fingerprint = digest(operation + ":" + input);
        var existing = db.query("""
                select fingerprint,state,result from ai_requests where user_id=? and request_id=?
                """, (r,n) -> {
            if (!fingerprint.equals(r.getString(1))) throw new ResponseStatusException(HttpStatus.CONFLICT);
            if ("FAILED".equals(r.getString(2))) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
            if (!operation.equals("IMAGE") && r.getString(3) == null)
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            return new Reservation(false, r.getString(3));
        },user,id);
        if (!existing.isEmpty()) return existing.getFirst();
        if (remaining(user) == 0) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        db.update("""
                insert into ai_requests(user_id,request_id,operation,fingerprint,state)
                values (?,?,?,?,'RESERVED')
                """, user,id,operation,fingerprint);
        return new Reservation(true,null);
    }

    @Transactional
    public void complete(int user, UUID id, String result, int tokens, BigDecimal cost) {
        db.update("""
                update ai_requests set state='DONE',result=?,tokens=?,estimated_usd=?
                where user_id=? and request_id=? and state='RESERVED'
                """,result,tokens,cost,user,id);
    }

    @Transactional
    public void fail(int user, UUID id) {
        fail(user,id,0);
    }

    @Transactional
    public void fail(int user, UUID id, int tokens) {
        db.update("update ai_requests set state='FAILED',tokens=? where user_id=? and request_id=? and state='RESERVED'",tokens,user,id);
    }

    @Scheduled(fixedDelay = 3600000)
    @Transactional
    public void expire() {
        db.update("update ai_requests set result=null where result is not null and created_at < now()-interval '24 hours'");
        db.update("update ai_requests set state='FAILED' where state='RESERVED' and created_at < now()-interval '1 hour'");
    }
}
