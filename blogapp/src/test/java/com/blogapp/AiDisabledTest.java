package com.blogapp;

import com.blogapp.services.OpenAiProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={
        "spring.datasource.url=${TEST_DB_URL}", "spring.datasource.username=${TEST_DB_USER}",
        "spring.datasource.password=${TEST_DB_PASSWORD}", "project.image=target/test-images",
        "app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.ai.enabled=false"})
@EnabledIfEnvironmentVariable(named="TEST_DB_URL",matches=".+")
class AiDisabledTest {
    @Autowired OpenAiProvider provider;

    @Test void bloggingContextStartsAndGenerationIsDisabled() {
        assertFalse(provider.available());
        var ex=assertThrows(ResponseStatusException.class,()->provider.complete("test","test"));
        assertEquals(503,ex.getStatusCode().value());
    }
}
