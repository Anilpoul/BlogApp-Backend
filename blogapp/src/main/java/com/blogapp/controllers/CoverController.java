package com.blogapp.controllers;

import com.blogapp.services.CoverJobs;
import com.blogapp.payloads.PostDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/ai/covers/{postId}")
@RequiredArgsConstructor
public class CoverController {
    private final CoverJobs jobs;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CoverJobs.Job queue(@PathVariable int postId, @RequestBody @Valid CoverJobs.Request request) {
        return jobs.queue(postId,request);
    }

    @GetMapping
    public List<CoverJobs.Job> latest(@PathVariable int postId) {
        return jobs.latest(postId).stream().toList();
    }

    @GetMapping("/{id}/preview")
    public ResponseEntity<byte[]> preview(@PathVariable int postId,@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_PNG).body(jobs.preview(postId,id));
    }

    @PostMapping("/{id}/attach")
    public PostDto attach(@PathVariable int postId,@PathVariable UUID id) {
        return jobs.attach(postId,id);
    }
}
