package com.blogapp.payloads;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record WritingRequest(@NotNull UUID requestId, @AssertTrue boolean consent, @NotNull Task task,
                             @Size(max=100) String title, @Size(max=10000) String content,
                             @Size(max=500) String brief, @PositiveOrZero Integer selectionStart,
                             @PositiveOrZero Integer selectionEnd) {
    public enum Task {
        DRAFT, OUTLINE, GRAMMAR, REWRITE, TONE, TITLE, TITLES, SUMMARY, INTRODUCTION, CONCLUSION,
        TOPICS, IMPROVE, TAGS, CATEGORY, SEO, CONTINUE
    }

    public WritingRequest {
        title=title==null ? "" : title;
        content=content==null ? "" : content;
        brief=brief==null ? "" : brief;
    }

    @Override public String toString() { return "WritingRequest[redacted]"; }
}
