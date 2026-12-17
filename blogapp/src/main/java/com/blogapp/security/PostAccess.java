package com.blogapp.security;

import com.blogapp.exceptions.ResourceNotFoundException;
import com.blogapp.models.Post;

public final class PostAccess {
    private PostAccess() {}

    public static Post readable(Post post) {
        if (!post.isDiscoverable() && !Ownership.canManage(
                post.getUser() == null ? null : post.getUser().getId())) {
            throw new ResourceNotFoundException("Post", "postId", post.getPostId());
        }
        return post;
    }
}
