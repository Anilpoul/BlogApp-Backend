package com.blogapp.services.impl;

import com.blogapp.security.Ownership;
import com.blogapp.security.PostAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import com.blogapp.payloads.CommentRequest;
import com.blogapp.exceptions.ResourceNotFoundException;
import com.blogapp.models.Comment;
import com.blogapp.models.Post;
import com.blogapp.models.User;
import com.blogapp.payloads.CommentDto;
import com.blogapp.repositories.CommentRepo;
import com.blogapp.repositories.PostRepo;
import com.blogapp.repositories.UserRepo;
import com.blogapp.services.CommentService;
import com.blogapp.mapper.BlogMapper;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private final PostRepo postRepo;

    private final UserRepo userRepo;

    private final CommentRepo commentRepo;

    private final BlogMapper mapper;

    @Override
    @Transactional
    public CommentDto createComment(CommentRequest commentDto, Integer postId) {
        Post post = this.postRepo.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post", "postId", postId));

        PostAccess.readable(post);
        User user = userRepo.getReferenceById(Ownership.current().getId());

        Comment comment = new Comment();
        comment.setUser(user);
        comment.setPost(post);
        comment.setContent(commentDto.content());
        Comment savedComment = this.commentRepo.save(comment);

        return mapper.comment(savedComment);
    }

    @Override
    public List<CommentDto> getCommentsByPost(Integer postId) {
        PostAccess.readable(postRepo.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post", "postId", postId)));
        List<Comment> comments = this.commentRepo.findByPostIdWithUser(postId);

        return comments.stream()
                .map(mapper::comment)
                .toList();
    }

    @Override
    @Transactional
    public void deleteComment(Integer commentId) {
        Comment comment = this.commentRepo.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment", "CommentId", commentId));
        PostAccess.readable(comment.getPost());
        Ownership.requireOwnerOrAdmin(comment.getUser() == null ? null : comment.getUser().getId());
        this.commentRepo.delete(comment);
    }
}
