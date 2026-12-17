package com.blogapp.services;

import jakarta.validation.Valid;
import com.blogapp.payloads.PostDto;
import com.blogapp.common.PageResponse;
import com.blogapp.payloads.PostRequest;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.data.domain.Page;
import java.util.List;

public interface PostService {

    PostDto createPost(@Valid PostRequest postDto, MultipartFile image, Integer userId, Integer categoryId);
    PostDto updatePost(PostRequest postDto, Integer postId);
    PostDto replaceImage(Integer postId, MultipartFile image);
    void deletePost(Integer postId);
    PageResponse<PostDto> saved(int page);
    boolean isSaved(int id);
    void bookmark(int id);
    void unbookmark(int id);
    PageResponse<PostDto> getAllPost(Integer pageNumber, Integer pageSize, String sortBy, String sortDir);
    PostDto getPostById(Integer postId);
    PostDto getPostBySlug(String slug);
    void checkImageAccess(String imageName);
    PageResponse<PostDto> getPostsByCategory(Integer categoryId, Integer pageNumber, Integer pageSize, String sortBy, String sortDir);
    List<PostDto> getPostsByUser(Integer userId);
    Page<PostDto> searchPost(String keyword, int page, int size);
}
