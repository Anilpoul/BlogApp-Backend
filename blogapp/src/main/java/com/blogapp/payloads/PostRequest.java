package com.blogapp.payloads;

import jakarta.validation.constraints.*;

public record PostRequest(@NotBlank @Size(max = 100) String postTitle,
                          @NotBlank @Size(max = 10000) String content) {}
