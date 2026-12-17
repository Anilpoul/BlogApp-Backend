package com.blogapp.services;

import com.blogapp.payloads.CommentRequest;
import com.blogapp.payloads.CommentDto;
import java.util.List;

public interface CommentService {
    CommentDto createComment(CommentRequest commentDto, Integer postId);
    List<CommentDto> getCommentsByPost(Integer postId);
    void deleteComment(Integer commentId);
}
