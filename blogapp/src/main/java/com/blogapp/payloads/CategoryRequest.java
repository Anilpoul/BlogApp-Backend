package com.blogapp.payloads;

import jakarta.validation.constraints.*;

public record CategoryRequest(@NotBlank @Size(min = 4, max = 100) String categoryTitle,
                              @NotBlank @Size(min = 10, max = 255) String categoryDescription) {}
