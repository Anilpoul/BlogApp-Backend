package com.blogapp.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.*;

@Entity
@Table(name = "post")
@Getter
@Setter
@NoArgsConstructor
public class Post extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer postId;

    @Version
    private long rowVersion;
    private java.time.Instant publishAt;

    @Column(nullable = false, updatable = false, unique = true, length = 150)
    private String slug;

    @Column(nullable = false, length = 12)
    private String status = "PUBLISHED";

    @Column(nullable = false, length = 12)
    private String visibility = "PUBLIC";

    public boolean isDiscoverable() {
        return "PUBLISHED".equals(status) && "PUBLIC".equals(visibility);
    }

    @Column(name = "post_title", length = 100, nullable = false)
    private String postTitle;

    @Column(name = "post_content", length = 10000)
    private String content;

    @Column(name = "image_name")
    private String imageName;

    @Column(name = "creation_date")
    private Date creationDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    private User user;

    @OneToMany(mappedBy = "post", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Comment> comments = new ArrayList<>();
}
