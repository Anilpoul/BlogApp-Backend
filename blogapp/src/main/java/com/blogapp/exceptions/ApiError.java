package com.blogapp.exceptions;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import java.io.IOException;
import java.util.Map;

public record ApiError(int status, String message, boolean success, Map<String, String> errors) {
    public static ApiError of(int status) {
        return new ApiError(status, HttpStatus.valueOf(status).getReasonPhrase(), false, Map.of());
    }

    public static void write(HttpServletResponse response, int status) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        JSON.writeValue(response.getOutputStream(), of(status));
    }

    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();
}
