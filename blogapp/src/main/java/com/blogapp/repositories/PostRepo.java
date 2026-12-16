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
    String PUBLIC = "p.status = 'PUBLISHED' and p.visibility = 'PUBLIC'";

    java.util.Optional<Post> findBySlug(String slug);
    List<Post> findByImageName(String imageName);

    @Query("select p from Post p where " + PUBLIC)
    @EntityGraph(attributePaths = {"category", "user"})
    Page<Post> published(Pageable pageable);

    @EntityGraph(attributePaths = {"category", "user"})
    List<Post> findByUser(User user);
    @Query("select p from Post p where " + PUBLIC + " and p.user = :user")
    @EntityGraph(attributePaths = {"category", "user"})
    List<Post> publishedByUser(User user);
    @Query("select p from Post p where " + PUBLIC + " and p.category = :category")
    @EntityGraph(attributePaths = {"category", "user"})
    Page<Post> findByCategory(Category category, Pageable pageable);
    @EntityGraph(attributePaths = {"category", "user"})
    @Query("select p from Post p where " + PUBLIC
            + " and (locate(lower(:term), lower(p.postTitle)) > 0 or locate(lower(:term), lower(p.content)) > 0)")
    Page<Post> search(String term, Pageable pageable);

    @Query("SELECT COUNT(p) FROM Post p WHERE " + PUBLIC)
    long countAllPosts();

    @Query("SELECT p.category.categoryTitle, COUNT(p) FROM Post p WHERE " + PUBLIC + " GROUP BY p.category.categoryTitle")
    List<Object[]> countPostsPerCategory();

    @Query("SELECT p.user.name, COUNT(p) FROM Post p WHERE " + PUBLIC + " GROUP BY p.user.name")
    List<Object[]> postCountByAuthor();
}
