package com.blogapp.exceptions;

import org.springframework.http.HttpStatus;
import java.net.http.HttpTimeoutException;
import java.net.SocketTimeoutException;

public final class AiProviderException extends RuntimeException {
    private final HttpStatus status;

    private AiProviderException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() { return status; }

    public static AiProviderException upstream(int code) {
        return switch (code) {
            case 401, 403 -> new AiProviderException(HttpStatus.BAD_GATEWAY,
                    "AI provider authentication failed. Contact the administrator.");
            case 429 -> new AiProviderException(HttpStatus.TOO_MANY_REQUESTS,
                    "AI provider limit reached. Try later.");
            case 408, 504 -> new AiProviderException(HttpStatus.GATEWAY_TIMEOUT,
                    "AI request timed out. Check your usage before trying again.");
            default -> new AiProviderException(HttpStatus.BAD_GATEWAY,
                    "AI provider returned an unusable response.");
        };
    }

    public static AiProviderException sanitized(Exception error) {
        for (Throwable cause=error; cause!=null; cause=cause.getCause()) {
            if (cause instanceof AiProviderException provider) return provider;
            if (cause instanceof HttpTimeoutException || cause instanceof SocketTimeoutException) return upstream(504);
        }
        return upstream(502);
    }
}
