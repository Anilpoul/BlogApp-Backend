package com.blogapp.services.impl;

import org.springframework.validation.annotation.Validated;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import com.blogapp.exceptions.ResourceNotFoundException;
import com.blogapp.models.Category;
import com.blogapp.models.Post;
import com.blogapp.models.User;
import com.blogapp.payloads.PostDto;
import com.blogapp.common.PageResponse;
import com.blogapp.payloads.PostRequest;
import com.blogapp.security.Ownership;
import com.blogapp.security.PostAccess;
import com.blogapp.services.FileService;
import org.springframework.web.multipart.MultipartFile;
import com.blogapp.repositories.CategoryRepo;
import com.blogapp.repositories.PostRepo;
import com.blogapp.repositories.UserRepo;
import com.blogapp.services.PostService;
import com.blogapp.mapper.BlogMapper;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
@Validated
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {

    private final PostRepo postRepo;

    private final BlogMapper mapper;
    private final FileService files;
    private final com.blogapp.services.PublicationHistory history;

    private final UserRepo userRepo;

    private final CategoryRepo categoryRepo;

    @Value("${app.image.base-url}")
    private String imageBaseUrl;

    private PostDto convertToDtoWithImageUrl(Post post) {
        PostDto postDto = mapper.post(post);
        postDto.setImageUrl(imageBaseUrl + post.getImageName());

        return postDto;
    }

    @Override
    @Transactional
    public PostDto createPost(PostRequest postDto, MultipartFile image, Integer userId, Integer categoryId) {
        if (Ownership.current().getId() != userId) throw new org.springframework.security.access.AccessDeniedException("Author mismatch");
        User user = this.userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "userId", userId));

        Category category = this.categoryRepo.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", "categoryId", categoryId));

        Post post = new Post();
        String stem = postDto.postTitle().toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        post.setSlug((stem.isEmpty() ? "post" : stem) + "-" + java.util.UUID.randomUUID());
        applyPublication(post, postDto);
        post.setPostTitle(postDto.postTitle());
        post.setContent(postDto.content());
        post.setImageName(image == null || image.isEmpty() ? "default.png" : files.store(image));
        post.setCreationDate(new Date());
        post.setUser(user);
        post.setCategory(category);

        Post newPost = this.postRepo.save(post);
        return convertToDtoWithImageUrl(newPost);
    }

    @Override
    @Transactional
    public PostDto updatePost(PostRequest postDto, Integer postId) {
        Post post = this.postRepo.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post", "postId", postId));

        authorize(post);
        if (postDto.rowVersion() != null && postDto.rowVersion() != post.getRowVersion()) {
            throw new org.springframework.dao.OptimisticLockingFailureException("Article has changed");
        }
        if (!postDto.postTitle().equals(post.getPostTitle()) || !postDto.content().equals(post.getContent())) {
            history.capture(post);
        }
        applyPublication(post, postDto);
        post.setPostTitle(postDto.postTitle());
        post.setContent(postDto.content());

        Post updatedPost = this.postRepo.saveAndFlush(post);
        return convertToDtoWithImageUrl(updatedPost);
    }

    @Override
    @Transactional
    public void deletePost(Integer postId) {
        Post post = this.postRepo.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post", "postId", postId));
        authorize(post);
        files.removeAfterCommit(post.getImageName());
        this.postRepo.delete(post);
    }

    private void applyPublication(Post post, PostRequest request) {
        if (request.publishAt() != null && !"DRAFT".equals(request.status())) {
            throw new IllegalArgumentException("Schedule a draft");
        }
        if (request.status() != null) {
            post.setPublishAt(request.publishAt());
            post.setStatus(request.status());
        }
        if (request.visibility() != null) post.setVisibility(request.visibility());
    }

    private void authorize(Post post) {
        Ownership.requireOwnerOrAdmin(post.getUser() == null ? null : post.getUser().getId());
    }

    @Override
    @Transactional
    public PostDto replaceImage(Integer postId, MultipartFile image) {
        Post post = postRepo.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post", "postId", postId));
        authorize(post);
        files.removeAfterCommit(post.getImageName());
        post.setImageName(files.store(image));
        postRepo.flush();
        return convertToDtoWithImageUrl(post);
    }

    static Pageable page(int number, int size, String property, String direction) {
        if (number < 0 || size < 1 || size > 100 || (long) number * size > Integer.MAX_VALUE
                || !java.util.Set.of("postId", "postTitle", "creationDate").contains(property)) {
            throw new IllegalArgumentException("Invalid page or sort property");
        }
        Sort sort = Sort.by(Sort.Direction.fromString(direction), property);
        return PageRequest.of(number, size, property.equals("postId") ? sort : sort.and(Sort.by("postId")));
    }

    @Override
    public PageResponse<PostDto> getAllPost(Integer pageNumber, Integer pageSize, String sortBy, String sortDir) {
        Pageable pageable = page(pageNumber, pageSize, sortBy, sortDir);

        Page<Post> pagePost = this.postRepo.published(Ownership.readerId(), pageable);
        return PageResponse.from(pagePost.map(this::convertToDtoWithImageUrl));
    }

    @Override
    public PostDto getPostById(Integer postId) {
        Post post = this.postRepo.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post", "postId", postId));
        return convertToDtoWithImageUrl(PostAccess.readable(post));
    }

    @Override
    public PostDto getPostBySlug(String slug) {
        return getPostById(postRepo.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Post", "slug", slug)).getPostId());
    }

    @Override
    public void checkImageAccess(String imageName) {
        if ("default.png".equals(imageName)) return;
        var posts = postRepo.findByImageName(imageName);
        if (posts.isEmpty()) throw new ResourceNotFoundException("Image", "name", imageName);
        posts.forEach(PostAccess::readable);
    }

    @Override
    public PageResponse<PostDto> getPostsByCategory(Integer categoryId, Integer pageNumber, Integer pageSize, String sortBy, String sortDir) {
        Pageable pageable = page(pageNumber, pageSize, sortBy, sortDir);

        Category category = this.categoryRepo.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", "categoryId", categoryId));

        Page<Post> pagePosts = this.postRepo.findByCategory(category, Ownership.readerId(), pageable);
        return PageResponse.from(pagePosts.map(this::convertToDtoWithImageUrl));
    }

    @Override
    public List<PostDto> getPostsByUser(Integer userId) {
        User user = this.userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "userId", userId));
        List<Post> posts = Ownership.canManage(userId) ? postRepo.findByUser(user) : postRepo.publishedByUser(user);

        return posts.stream()
                .map(this::convertToDtoWithImageUrl)
                .collect(Collectors.toList());
    }

    @Override
    public Page<PostDto> searchPost(String keyword, int pageNumber, int pageSize) {
        if (keyword == null || keyword.length() > 255 || keyword.trim().isEmpty()) {
            throw new IllegalArgumentException("Keyword must not be empty");
        }

        Pageable pageable = page(pageNumber, pageSize, "creationDate", "desc");

        Page<Post> postPage = postRepo.search(keyword.trim(), Ownership.readerId(), pageable);

        return postPage.map(this::convertToDtoWithImageUrl);
    }

    @Override
    public PageResponse<PostDto> saved(int number) {
        var reader = Ownership.current();
        boolean admin = reader.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return PageResponse.from(postRepo.saved(reader.getId(), admin, page(number, 10, "postId", "desc"))
                .map(this::convertToDtoWithImageUrl));
    }

    @Override
    public boolean isSaved(int id) {
        return postRepo.isSaved(Ownership.current().getId(), id);
    }

    @Override
    @Transactional
    public void bookmark(int id) {
        getPostById(id);
        postRepo.bookmark(Ownership.current().getId(), id);
    }

    @Override
    @Transactional
    public void unbookmark(int id) {
        postRepo.unbookmark(Ownership.current().getId(), id);
    }
}
