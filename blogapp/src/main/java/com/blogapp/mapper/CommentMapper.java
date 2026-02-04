package com.blogapp.mapper;

import com.blogapp.models.Comment;
import com.blogapp.models.Post;
import com.blogapp.models.User;
import com.blogapp.payloads.CommentDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class CommentMapper {

    public CommentDto toDto(Comment comment) {
        CommentDto dto = new CommentDto();
        dto.setId(comment.getId());
        dto.setContent(comment.getContent());
        log.info(comment.getUser().getName());

        if (comment.getUser() != null && comment.getUser().getName() != null) {
            dto.setUsername(comment.getUser().getName());
        } else {
            dto.setUsername("Anonymous");
        }

        return dto;
    }

    public Comment toEntity(CommentDto dto, Post post, User user) {
        Comment comment = new Comment();
        comment.setContent(dto.getContent());
        comment.setPost(post);
        comment.setUser(user);
        return comment;
    }
}
