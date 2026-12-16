package com.blogapp.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import com.blogapp.config.AppConstants;
import com.blogapp.payloads.ApiResponse;
import com.blogapp.payloads.PostDto;
import com.blogapp.common.PageResponse;
import com.blogapp.payloads.PostRequest;
import com.blogapp.services.FileService;
import com.blogapp.services.PostService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.*;
import java.io.IOException;
import org.springframework.web.multipart.MultipartFile;
import java.io.InputStream;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    private final FileService fileService;
    private final com.blogapp.services.PublicationHistory history;

    @GetMapping("/publication/posts/{id}/revisions")
    public List<com.blogapp.services.PublicationHistory.Revision> revisions(
            @PathVariable int id, @RequestParam(defaultValue = "0") int page) {
        return history.revisions(id, page);
    }

    @PostMapping({"/user/{userId}/category/{categoryId}/posts", "/publication/user/{userId}/category/{categoryId}/posts"})
    public ResponseEntity<PostDto> createPost(
            @RequestParam("postTitle") String postTitle,
            @RequestParam("content") String content,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String visibility,
            @RequestParam(required = false) java.time.Instant publishAt,
            @RequestParam(value = "image", required = false) MultipartFile image,
            @PathVariable Integer userId,
            @PathVariable Integer categoryId) {
        var createdPostDto = postService.createPost(new PostRequest(postTitle, content, status, visibility, null, publishAt), image, userId, categoryId);
        return new ResponseEntity<>(createdPostDto, HttpStatus.CREATED);
    }

    @GetMapping("/category/{categoryId}/posts")
    public ResponseEntity<PageResponse<PostDto>> getPostByCategory(
            @PathVariable Integer categoryId,
            @RequestParam(value = "pageNumber", defaultValue = "0", required = false) Integer pageNumber,
            @RequestParam(value = "pageSize", defaultValue = "10", required = false) Integer pageSize,
            @RequestParam(value = "sortBy", defaultValue = "postId", required = false) String sortBy,
            @RequestParam(value = "sortDir", defaultValue = "asc", required = false) String sortDir
    ) {
        PageResponse<PostDto> response = this.postService.getPostsByCategory(categoryId, pageNumber, pageSize, sortBy, sortDir);
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @GetMapping("/user/{userId}/posts")
    public ResponseEntity<List<PostDto>> getPostsByUser(@PathVariable Integer userId){
        List<PostDto> posts = this.postService.getPostsByUser(userId);
        return new ResponseEntity<>(posts, HttpStatus.OK);
    }

    @GetMapping("/me/saved")
    public PageResponse<PostDto> saved(@RequestParam(defaultValue = "0") int page) {
        return postService.saved(page);
    }

    @GetMapping("/me/saved/{id}")
    public boolean isSaved(@PathVariable int id) {
        return postService.isSaved(id);
    }

    @PutMapping("/me/saved/{id}")
    public void bookmark(@PathVariable int id) {
        postService.bookmark(id);
    }

    @DeleteMapping("/me/saved/{id}")
    public void unbookmark(@PathVariable int id) {
        postService.unbookmark(id);
    }

    @GetMapping("/posts")
    public ResponseEntity<PageResponse<PostDto>> getAllPosts(
            @RequestParam(value = "pageNumber", defaultValue = AppConstants.PAGE_NUMBER, required = false) Integer pageNumber,
            @RequestParam(value = "pageSize", defaultValue = AppConstants.PAGE_SIZE, required = false) Integer pageSize,
            @RequestParam(value = "sortBy", defaultValue = AppConstants.SORT_BY, required = false) String sortBy,
            @RequestParam(value = "sortDir", defaultValue = AppConstants.SORT_DIR, required = false) String sortDir) {
        return new ResponseEntity<>(this.postService.getAllPost(pageNumber, pageSize, sortBy, sortDir), HttpStatus.OK);
    }

    @GetMapping("/posts/{postId}")
    public ResponseEntity<PostDto> getPostById(@PathVariable Integer postId){
        return new ResponseEntity<>(this.postService.getPostById(postId), HttpStatus.OK);
    }

    @DeleteMapping("/posts/{postId}")
    public ApiResponse deletePost(@PathVariable Integer postId){
        this.postService.deletePost(postId);
        return new ApiResponse("Post is Deleted Successfully! ", true);
    }

    @GetMapping("/posts/slug/{slug}")
    public PostDto bySlug(@PathVariable String slug) {
        return postService.getPostBySlug(slug);
    }

    @PutMapping({"/posts/{postId}", "/publication/posts/{postId}"})
    public ResponseEntity<PostDto> updatePost(@Valid @RequestBody PostRequest postDto, @PathVariable Integer postId){
        return new ResponseEntity<>(this.postService.updatePost(postDto, postId), HttpStatus.OK);
    }

    @GetMapping("/posts/search")
    public ResponseEntity<Page<PostDto>> searchInPost(
            @RequestParam("keyword") String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        Page<PostDto> posts = postService.searchPost(keyword, page, size);
        return ResponseEntity.ok(posts);
    }

    @PostMapping("/posts/image/upload/{postId}")
    public ResponseEntity<PostDto> uploadFile(@RequestParam MultipartFile image, @PathVariable Integer postId) throws IOException {
        return ResponseEntity.ok(postService.replaceImage(postId, image));
    }

    @GetMapping(value = "/posts/images/{imageName}")
    public void downloadImage(@PathVariable("imageName") String imageName, HttpServletResponse response) throws IOException {
        postService.checkImageAccess(imageName);
        response.setHeader("Cache-Control", "private, no-store");
        try (InputStream resource = fileService.getResource(imageName)) {

            response.setContentType(org.springframework.http.MediaTypeFactory.getMediaType(imageName)
                    .orElse(MediaType.APPLICATION_OCTET_STREAM).toString());

            StreamUtils.copy(resource, response.getOutputStream());
        }
    }
}
