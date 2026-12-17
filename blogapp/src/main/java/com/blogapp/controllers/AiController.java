package com.blogapp.controllers;

import com.blogapp.services.WritingAssistant;
import com.blogapp.payloads.WritingRequest;
import com.blogapp.payloads.WritingSuggestion;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {
    private final WritingAssistant writing;

    @GetMapping("/status")
    public WritingAssistant.Status status() {
        return writing.status();
    }

    @GetMapping("/connectivity")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void verifyModel() {
        writing.verifyModel();
    }

    @PostMapping("/writing")
    public WritingSuggestion suggest(@RequestBody @Valid WritingRequest request) {
        return writing.suggest(request);
    }
}
