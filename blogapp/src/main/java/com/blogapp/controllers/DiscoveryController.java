package com.blogapp.controllers;

import com.blogapp.payloads.DiscoveryResult;
import com.blogapp.services.DiscoveryService;
import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/discovery")
public class DiscoveryController {
    private final DiscoveryService discovery;

    @PostMapping("/articles/{id}/index")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void index(@PathVariable int id,@Valid @RequestBody DiscoveryService.IndexRequest request) {
        discovery.index(id,request);
    }

    @GetMapping("/articles/{id}/related")
    public List<DiscoveryResult> related(@PathVariable int id) {
        return discovery.related(id);
    }

    @GetMapping("/recommendations")
    public List<DiscoveryResult> recommendations() {
        return discovery.recommendations();
    }

    @PostMapping("/search")
    public List<DiscoveryResult> search(@Valid @RequestBody DiscoveryService.Query query) {
        return discovery.search(query);
    }

    @PostMapping("/ask")
    public DiscoveryService.Answer ask(@Valid @RequestBody DiscoveryService.Query query) throws JsonProcessingException {
        return discovery.ask(query);
    }
}
