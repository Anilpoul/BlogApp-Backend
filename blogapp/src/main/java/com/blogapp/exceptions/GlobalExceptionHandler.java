package com.blogapp.exceptions;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.ErrorResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import java.util.*;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> invalid(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new TreeMap<>();
        ex.getBindingResult().getFieldErrors().forEach(e -> errors.putIfAbsent(e.getField(), e.getDefaultMessage()));
        return ResponseEntity.badRequest().body(new ApiError(400, "Validation failed", false, errors));
    }

    @ExceptionHandler(AiProviderException.class)
    ResponseEntity<ApiError> provider(AiProviderException ex) {
        return ResponseEntity.status(ex.status()).body(new ApiError(ex.status().value(),
                ex.getMessage(),false,Map.of()));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handle(Exception ex) {
        int status = switch (ex) {
            case AuthenticationException e -> 401;
            case AccessDeniedException e -> 403;
            case ResourceNotFoundException e -> 404;
            case EmailAlreadyExistsException e -> 409;
            case DataIntegrityViolationException e -> 409;
            case org.springframework.dao.OptimisticLockingFailureException e -> 409;
            case org.springframework.web.multipart.MaxUploadSizeExceededException e -> 413;
            case ErrorResponse e -> e.getStatusCode().value();
            case IllegalArgumentException e -> 400;
            case org.springframework.beans.TypeMismatchException e -> 400;
            case org.springframework.http.converter.HttpMessageNotReadableException e -> 400;
            case jakarta.validation.ConstraintViolationException e -> 400;
            default -> 500;
        };
        if (status >= 500) org.slf4j.LoggerFactory.getLogger(getClass()).atError()
                .addKeyValue("exception", ex.getClass().getName()).log("Request failed");
        return ResponseEntity.status(status).body(ApiError.of(status));
    }
}
