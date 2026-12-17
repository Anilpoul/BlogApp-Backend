package com.blogapp.payloads;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Date;
import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
public class PostDto {

    private Integer postId;
    private long rowVersion;
    private java.time.Instant publishAt;
    private String slug;
    private String status;
    private String visibility;
    private String postTitle;
    private String content;
    private String imageName;

    private String imageUrl;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Kolkata")
    private Date creationDate;

    private UserResponseDto user;
    private CategoryDto category;

    private Set<CommentDto> comments = new HashSet<>();
}
