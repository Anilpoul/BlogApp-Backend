package com.blogapp.services;

import com.blogapp.models.Post;
import com.blogapp.repositories.PostRepo;
import com.blogapp.security.Ownership;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CoverJobs {
    private final JdbcTemplate db;
    private final PostRepo posts;
    private final AiLedger ledger;
    private final AiSettings config;
    private final OpenAiProvider provider;
    private final PostService service;

    public record Request(@NotNull UUID requestId, @AssertTrue boolean consent,
                          @NotNull @Size(max=800) String brief, boolean includeArticle) {
        @Override public String toString() { return "CoverRequest[redacted]"; }
    }
    public record Job(UUID id, String state, Instant expiresAt) {}

    private Post owned(int id) {
        var post = posts.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Ownership.requireOwnerOrAdmin(post.getUser()==null ? null : post.getUser().getId());
        return post;
    }

    @Transactional
    public Job queue(int postId, Request request) {
        var post = owned(postId);
        if (!request.includeArticle() && request.brief().isBlank()) throw new IllegalArgumentException();
        if (!provider.available() || config.getImageModel()==null || config.getImageModel().isBlank())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        int user = Ownership.current().getId();
        if (ledger.reserve(user,request.requestId(),"IMAGE",postId+":"+request.includeArticle()+":"+request.brief()).fresh()) {
            db.update("""
                    insert into cover_jobs(user_id,request_id,post_id,post_version,state,brief,include_article)
                    values(?,?,?,?,'QUEUED',?,?)
                    """,user,request.requestId(),postId,post.getRowVersion(),request.brief(),request.includeArticle());
        }
        return find(user,postId,request.requestId()).orElseThrow(()->new ResponseStatusException(HttpStatus.GONE));
    }

    @Transactional(readOnly=true)
    public Optional<Job> latest(int postId) {
        owned(postId);
        return find(Ownership.current().getId(),postId,null);
    }

    private Optional<Job> find(int user,int post,UUID id) {
        return db.query("""
                select request_id,case when expires_at<=now() and state not in ('ATTACHED','FAILED')
                    then 'EXPIRED' else state end,expires_at
                from cover_jobs where user_id=? and post_id=? and request_id=coalesce(cast(? as uuid),request_id)
                order by created_at desc limit 1
                """, (r,n)->new Job(r.getObject(1,UUID.class),r.getString(2),r.getTimestamp(3).toInstant()),
                user,post,id).stream().findFirst();
    }

    @Transactional(readOnly = true)
    public byte[] preview(int postId,UUID job) {
        owned(postId);
        return db.query("""
                select preview from cover_jobs where user_id=? and post_id=? and request_id=?
                and state='READY' and expires_at>now()
                """,(r,n)->r.getBytes(1),Ownership.current().getId(),postId,job).stream().findFirst()
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional
    public com.blogapp.payloads.PostDto attach(int postId,UUID job) {
        Post post = owned(postId);
        byte[] bytes = preview(postId,job);
        int count = db.update("""
                update cover_jobs set state='ATTACHED',preview=null
                where user_id=? and request_id=? and post_id=? and post_version=? and state='READY' and expires_at>now()
                """,Ownership.current().getId(),job,postId,post.getRowVersion());
        if (count!=1) throw new ResponseStatusException(HttpStatus.CONFLICT);
        return service.replaceImage(postId,new GeneratedPng(bytes));
    }

    private record GeneratedPng(byte[] bytes) implements org.springframework.web.multipart.MultipartFile {
        public String getName() { return "image"; }
        public String getOriginalFilename() { return "cover.png"; }
        public String getContentType() { return "image/png"; }
        public boolean isEmpty() { return bytes.length==0; }
        public long getSize() { return bytes.length; }
        public byte[] getBytes() { return bytes.clone(); }
        public java.io.InputStream getInputStream() { return new java.io.ByteArrayInputStream(bytes); }
        public void transferTo(java.io.File dest) throws java.io.IOException {
            java.nio.file.Files.write(dest.toPath(),bytes);
        }
    }
}
