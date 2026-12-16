package com.blogapp.controllers;

import com.blogapp.services.WritingAssistant;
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

    @PostMapping("/writing")
    public WritingAssistant.Suggestion suggest(@RequestBody @Valid WritingAssistant.Request request) {
        return writing.suggest(request);
    }
}
