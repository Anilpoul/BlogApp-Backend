package com.blogapp.payloads;

import jakarta.validation.constraints.*;

public record CommentRequest(@NotBlank @Size(max = 255) String content) {}
