package com.blogapp.payloads;

import jakarta.validation.constraints.*;

public record PostRequest(@NotBlank @Size(max = 100) String postTitle,
                          @NotBlank @Size(max = 10000) String content,
                          @Pattern(regexp = "DRAFT|PUBLISHED") String status,
                          @Pattern(regexp = "PUBLIC|PRIVATE") String visibility) {}
