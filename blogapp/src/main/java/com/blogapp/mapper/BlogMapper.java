package com.blogapp.mapper;

import com.blogapp.models.*;
import com.blogapp.payloads.*;
import org.mapstruct.*;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BlogMapper {
    @Mapping(target = "categoryIds", expression = "java(readerCategories(user))")
    UserDto profile(User user);
    default java.util.Set<Integer> readerCategories(User user) {
        return user.getId().equals(com.blogapp.security.Ownership.readerId())
                ? java.util.Set.copyOf(user.getCategoryIds()) : null;
    }

    UserResponseDto author(User user);
    CategoryDto category(Category category);

    @Mapping(target = "username", source = "user.name", defaultValue = "Anonymous")
    @Mapping(target = "userId", source = "user.id")
    CommentDto comment(Comment comment);

    @Mapping(target = "imageUrl", ignore = true)
    PostDto post(Post post);

    DiscoveryResult discovery(com.blogapp.services.DiscoveryStore.Source source);
}
