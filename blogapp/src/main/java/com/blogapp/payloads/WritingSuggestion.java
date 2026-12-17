package com.blogapp.payloads;

public record WritingSuggestion(String text, int remaining) {
    @Override public String toString() { return "WritingSuggestion[redacted]"; }
}
