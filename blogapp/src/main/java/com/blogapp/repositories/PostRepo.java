package com.blogapp.repositories;

import org.springframework.data.jpa.repository.EntityGraph;
import com.blogapp.models.Category;
import com.blogapp.models.Post;
import com.blogapp.models.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface PostRepo extends JpaRepository<Post, Integer> {
    @Override
    @EntityGraph(attributePaths = {"category", "user"})
    Page<Post> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"category", "user"})
    List<Post> findByUser(User user);
    @EntityGraph(attributePaths = {"category", "user"})
    Page<Post> findByCategory(Category category, Pageable pageable);
    @EntityGraph(attributePaths = {"category", "user"})
    Page<Post> findByPostTitleContainingIgnoreCaseOrContentContainingIgnoreCase(String title, String content, Pageable pageable);

    @Query("SELECT COUNT(p) FROM Post p")
    long countAllPosts();

    @Query("SELECT p.category.categoryTitle, COUNT(p) FROM Post p GROUP BY p.category.categoryTitle")
    List<Object[]> countPostsPerCategory();

    @Query("SELECT p.user.name, COUNT(p) FROM Post p GROUP BY p.user.name")
    List<Object[]> postCountByAuthor();
}
