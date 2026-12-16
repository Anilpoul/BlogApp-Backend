package com.blogapp.payloads;

import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.JsonProperty;

public record RegisterRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(min = 10, max = 255) String about,
        java.util.Set<@NotNull @Positive Integer> categoryIds,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @NotBlank @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,20}$",
                message = "Use 8-20 characters including uppercase, lowercase, digit and special character")
        String password) {
    @Override public String toString() { return "RegisterRequest[redacted]"; }
}
