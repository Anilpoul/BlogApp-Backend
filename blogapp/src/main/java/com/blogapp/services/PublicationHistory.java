package com.blogapp.services;

import com.blogapp.models.Post;
import com.blogapp.repositories.PostRepo;
import com.blogapp.security.Ownership;
import com.blogapp.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PublicationHistory {
    private final JdbcTemplate db;
    private final PostRepo posts;

    public record Revision(long version, String postTitle, String content, Instant savedAt) {}

    @Transactional(readOnly = true)
    public List<Revision> revisions(int id, int page) {
        if (page < 0) throw new IllegalArgumentException();
        Post post = posts.findById(id).orElseThrow(() -> new ResourceNotFoundException("Post","id",id));
        Ownership.requireOwnerOrAdmin(post.getUser() == null ? null : post.getUser().getId());
        return db.query("""
                select version,title,body,saved_at from post_revisions
                where post_id=? order by version desc limit 10 offset ?
                """, (rs, n) -> new Revision(rs.getLong(1), rs.getString(2), rs.getString(3),
                rs.getTimestamp(4).toInstant()), id, page * 10L);
    }

    public void capture(Post post) {
        db.update("""
                insert into post_revisions(post_id,version,title,body) values (?,?,?,?)
                on conflict do nothing
                """, post.getPostId(), post.getRowVersion(), post.getPostTitle(), post.getContent());
    }

    @Scheduled(fixedDelay = 30000)
    @Transactional
    public void publishDue() {
        db.update("""
                update post set status='PUBLISHED', publish_at=null, row_version=row_version+1,
                    creation_date=now(), updated_at=now()
                where status='DRAFT' and publish_at<=now()
                """);
    }
}
