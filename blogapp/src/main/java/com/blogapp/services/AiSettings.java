package com.blogapp.services;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

@Component
@ConfigurationProperties("app.ai")
@Getter
@Setter
@Validated
public class AiSettings {
    private boolean enabled;
    @NotBlank
    private String baseUrl = "https://api.openai.com";
    @NotBlank
    private String model = "gpt-5.4-mini";
    @DecimalMin("0") @DecimalMax("2")
    private double temperature = 0.4;
    @Min(1) @Max(32768)
    private int maxCompletionTokens = 4096;
    @NotNull
    private java.time.Duration connectTimeout = java.time.Duration.ofSeconds(8);
    @NotNull
    private java.time.Duration readTimeout = java.time.Duration.ofSeconds(120);
    private java.util.Map<@Positive Integer, @NotNull @Min(0) @Max(10000) Integer> userLimits = new java.util.HashMap<>();

    public int limitFor(int user) {
        return userLimits.getOrDefault(user,dailyLimit);
    }
    @Min(0) @Max(10000)
    private int dailyLimit = 10;
    @PositiveOrZero
    private BigDecimal usdPerMillionTokens;
    private String imageModel;
    @Size(max=180)
    private String embeddingModel;
    @PositiveOrZero
    private BigDecimal usdPerMillionEmbeddingTokens;

    @AssertTrue(message="AI timeouts must be positive and at most 10 minutes")
    public boolean isTimeoutValid() {
        return java.util.stream.Stream.of(connectTimeout,readTimeout).allMatch(d ->
                d != null && d.toMillis() >= 1 && d.compareTo(java.time.Duration.ofMinutes(10)) <= 0);
    }

    public boolean embeddingsEnabled() {
        return enabled && embeddingModel != null && !embeddingModel.isBlank();
    }
    @PositiveOrZero
    private BigDecimal usdPerImage;
}
