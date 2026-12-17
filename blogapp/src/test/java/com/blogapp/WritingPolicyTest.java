package com.blogapp;

import com.blogapp.exceptions.AiProviderException;
import com.blogapp.models.Category;
import com.blogapp.payloads.WritingRequest;
import com.blogapp.repositories.CategoryRepo;
import com.blogapp.services.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import java.util.*;
import static com.blogapp.payloads.WritingRequest.Task.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WritingPolicyTest {
    private final CategoryRepo categories=mock(CategoryRepo.class);
    private final WritingPolicy policy=new WritingPolicy(categories);

    private WritingRequest request(WritingRequest.Task task,String content) {
        return new WritingRequest(UUID.randomUUID(),true,task,"Java",content,"",null,null);
    }

    @Test void startupDoesNotRequireCredentialsOrMakeCalls() {
        var settings=new AiSettings();
        var environment=mock(org.springframework.core.env.Environment.class);
        assertFalse(new OpenAiProvider(settings,environment).available());
        verifyNoInteractions(environment);
        settings.setEnabled(true);
        assertFalse(new OpenAiProvider(settings,new MockEnvironment()).available());
        settings.setUserLimits(Map.of(7,3));
        assertEquals(3,settings.limitFor(7));
        assertEquals(10,settings.limitFor(8));
    }

    @Test void resolvesOnlyTheRequestedVariableWithoutCallingTheProvider() throws java.io.IOException {
        var props=org.springframework.core.io.support.PropertiesLoaderUtils.loadProperties(
                new org.springframework.core.io.ClassPathResource("application.properties"));
        var env=new MockEnvironment().withProperty("spring.ai.openai.api-key",
                props.getProperty("spring.ai.openai.api-key"));
        var settings=new AiSettings();
        settings.setEnabled(true);
        assertFalse(new OpenAiProvider(settings,env).available());
        env.setProperty("OPEN_API_KEY",UUID.randomUUID().toString());
        assertTrue(new OpenAiProvider(settings,env).available());
        settings.setBaseUrl("https://example.org");
        assertThrows(IllegalStateException.class,()->new OpenAiProvider(settings,env));
    }

    @Test void selectionPreservesSurroundingArticleAndRejectsBadOffsets() {
        var r=new WritingRequest(UUID.randomUUID(),true,REWRITE,"","before text after","",7,11);
        var plan=policy.plan(r);
        assertFalse(plan.input().contains("before"));
        assertEquals("before words after",policy.validate(r,plan,"words"));
        assertThrows(IllegalArgumentException.class,()->policy.plan(
                new WritingRequest(UUID.randomUUID(),true,REWRITE,"","x","",0,4)));
        assertThrows(AiProviderException.class,()->policy.validate(r,plan,"x".repeat(10000)));
        var code=new WritingRequest(UUID.randomUUID(),true,REWRITE,"","use `code`","",5,9);
        assertThrows(AiProviderException.class,()->policy.validate(code,policy.plan(code),"other"));
    }

    @Test void preservesListsInlineMarkupAndCode() {
        String content="## Heading\n- **bold** and *italic*\n1. `Map`\n```java\nint n = 3;\n```";
        var r=request(GRAMMAR,content);
        var plan=policy.plan(r);
        assertEquals(content,policy.validate(r,plan,content));
        for (String token:List.of("## ","- ","**","1. ","int n","Map"))
            assertThrows(AiProviderException.class,()->policy.validate(r,plan,content.replace(token,"")));
    }

    @Test void validatesSuggestionsBeforeTheyReachAuthors() {
        var c=new Category();
        c.setCategoryTitle("Engineering");
        when(categories.findAll()).thenReturn(List.of(c));
        var r=request(CATEGORY,"Spring");
        var plan=policy.plan(r);
        assertTrue(plan.input().contains("Engineering"));
        assertThrows(AiProviderException.class,()->policy.validate(r,plan,"Invented"));
        assertEquals("Engineering",policy.validate(r,plan,"Engineering"));
        var titles=request(TITLES,"Spring");
        var options=policy.plan(titles);
        assertEquals(5,policy.validate(titles,options,"A\nB\nC\nD\nE").lines().count());
        assertThrows(AiProviderException.class,()->policy.validate(titles,options,"A\nB\nC\nD\nA"));
        var seo=request(SEO,"Post");
        assertThrows(AiProviderException.class,()->policy.validate(seo,policy.plan(seo),"s".repeat(161)));
        assertThrows(IllegalArgumentException.class,()->policy.plan(request(CONTINUE,"x".repeat(10000))));
        for (var task:WritingRequest.Task.values()) assertFalse(policy.plan(request(task,"Post")).instruction().isBlank());
    }
}
