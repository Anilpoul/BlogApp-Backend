package com.blogapp.payloads;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CommentDto {

    private int id;
    private Integer userId;

    private String content;

    private String username;

}
