package com.blogapp.mapper;

import com.blogapp.models.*;
import com.blogapp.payloads.*;
import org.mapstruct.*;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BlogMapper {
    UserDto profile(User user);
    UserResponseDto author(User user);
    CategoryDto category(Category category);

    @Mapping(target = "username", source = "user.name", defaultValue = "Anonymous")
    CommentDto comment(Comment comment);

    @Mapping(target = "imageUrl", ignore = true)
    PostDto post(Post post);
}
