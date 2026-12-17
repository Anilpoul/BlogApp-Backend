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

    String FEED = PUBLIC + " and not exists (select u.id from User u where u.id = :reader"
            + " and u.categoryIds is not empty and p.category.categoryId not member of u.categoryIds)";

    @Query("select p from Post p where p.postId in (select s from User u join u.savedPostIds s where u.id = :reader)"
            + " and ((" + PUBLIC + ") or p.user.id = :reader or :admin = true)")
    @EntityGraph(attributePaths = {"category", "user"})
    Page<Post> saved(Integer reader, boolean admin, Pageable pageable);

    @Query(value = "select exists(select 1 from saved_posts where user_id = :reader and post_id = :post)", nativeQuery = true)
    boolean isSaved(int reader, int post);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "insert into saved_posts(user_id, post_id) values (:reader, :post) on conflict do nothing", nativeQuery = true)
    void bookmark(int reader, int post);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "delete from saved_posts where user_id = :reader and post_id = :post", nativeQuery = true)
    void unbookmark(int reader, int post);

    @Query("select p from Post p where " + FEED)
    @EntityGraph(attributePaths = {"category", "user"})
    Page<Post> published(Integer reader, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "user"})
    List<Post> findByUser(User user);
    @Query("select p from Post p where " + PUBLIC + " and p.user = :user")
    @EntityGraph(attributePaths = {"category", "user"})
    List<Post> publishedByUser(User user);
    @Query("select p from Post p where " + FEED + " and p.category = :category")
    @EntityGraph(attributePaths = {"category", "user"})
    Page<Post> findByCategory(Category category, Integer reader, Pageable pageable);
    @EntityGraph(attributePaths = {"category", "user"})
    @Query("select p from Post p where " + FEED
            + " and (locate(lower(:term), lower(p.postTitle)) > 0 or locate(lower(:term), lower(p.content)) > 0)")
    Page<Post> search(String term, Integer reader, Pageable pageable);

    @Query("SELECT COUNT(p) FROM Post p WHERE " + PUBLIC)
    long countAllPosts();

    @Query("SELECT p.category.categoryTitle, COUNT(p) FROM Post p WHERE " + PUBLIC + " GROUP BY p.category.categoryTitle")
    List<Object[]> countPostsPerCategory();

    @Query("SELECT p.user.name, COUNT(p) FROM Post p WHERE " + PUBLIC + " GROUP BY p.user.name")
    List<Object[]> postCountByAuthor();
}
