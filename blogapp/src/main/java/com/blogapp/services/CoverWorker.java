package com.blogapp.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.io.*;
import java.util.*;

@Component
@RequiredArgsConstructor
public class CoverWorker {
    private final JdbcTemplate db;
    private final AiLedger ledger;
    private final AiSettings config;
    private final ObjectMapper json;
    private final TransactionTemplate transaction;

    private record Work(int user,UUID id,String brief) {
        @Override public String toString() { return "CoverWork[redacted]"; }
    }

    @Scheduled(fixedDelayString = "${app.cover-delay-ms:5000}",initialDelayString = "${app.cover-delay-ms:5000}")
    public void process() {
        db.update("""
                update cover_jobs set state='EXPIRED',preview=null,brief=null
                where expires_at<=now() and state in ('READY','QUEUED','WORKING')
                """);
        if (!config.isEnabled() || config.getImageModel()==null || config.getImageModel().isBlank()) return;
        var claimed = db.query("""
                with candidate as (
                    select user_id,request_id from cover_jobs where state='QUEUED' and expires_at>now()
                    order by created_at limit 1 for update skip locked
                )
                update cover_jobs j set state='WORKING' from candidate c
                where j.user_id=c.user_id and j.request_id=c.request_id
                returning j.user_id,j.request_id,j.brief
                """, (r,n)->new Work(r.getInt(1),r.getObject(2,UUID.class),r.getString(3)));
        if (claimed.isEmpty()) return;
        var work = claimed.getFirst();
        try {
            byte[] preview = generate(work.brief());
            transaction.executeWithoutResult(tx -> {
                db.update("""
                        update cover_jobs set state='READY',preview=?,brief=null
                        where user_id=? and request_id=? and state='WORKING' and expires_at>now()
                        """,preview,work.user(),work.id());
                ledger.complete(work.user(),work.id(),null,0,config.getUsdPerImage());
            });
        } catch (RuntimeException e) {
            transaction.executeWithoutResult(tx -> {
                db.update("update cover_jobs set state='FAILED',brief=null where user_id=? and request_id=? and state='WORKING'",
                        work.user(),work.id());
                ledger.fail(work.user(),work.id());
            });
        }
    }

    private byte[] generate(String brief) {
        return WritingAssistant.client().baseUrl(config.getBaseUrl()).build().post().uri("/v1/images/generations")
                .headers(h->h.setBearerAuth(WritingAssistant.key(config))).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("model",config.getImageModel(),"prompt",brief,"n",1,"response_format","b64_json"))
                .exchange((request,response)->{
                    if (!response.getStatusCode().is2xxSuccessful()) throw new IOException("Image provider error");
                    int limit = 14*1024*1024;
                    byte[] raw = response.getBody().readNBytes(limit+1);
                    if (raw.length>limit) throw new IOException("Image response too large");
                    String encoded = json.readTree(raw).path("data").path(0).path("b64_json").asText();
                    return sanitize(Base64.getDecoder().decode(encoded));
                });
    }

    private byte[] sanitize(byte[] input) throws IOException {
        try (var stream=ImageIO.createImageInputStream(new ByteArrayInputStream(input))) {
            var readers=ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IOException("Invalid preview");
            var reader=readers.next();
            try {
                reader.setInput(stream);
                if (!Set.of("png","jpeg").contains(reader.getFormatName().toLowerCase(Locale.ROOT)) ||
                        (long) reader.getWidth(0)*reader.getHeight(0)>12000000)
                    throw new IOException("Unsupported preview");
                var out=new ByteArrayOutputStream();
                if (!ImageIO.write(reader.read(0),"png",out) || out.size()>10*1024*1024)
                    throw new IOException("Invalid image size");
                return out.toByteArray();
            } finally {reader.dispose();}
        }
    }
}
