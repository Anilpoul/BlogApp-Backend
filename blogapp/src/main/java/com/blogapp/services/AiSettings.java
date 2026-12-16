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
    private String baseUrl = "http://localhost:11434";
    private String model = "llama3.2";
    private String apiKey;
    @Min(0) @Max(10000)
    private int dailyLimit = 10;
    @PositiveOrZero
    private BigDecimal usdPerMillionTokens;
    private String imageModel;
    @PositiveOrZero
    private BigDecimal usdPerImage;
}
