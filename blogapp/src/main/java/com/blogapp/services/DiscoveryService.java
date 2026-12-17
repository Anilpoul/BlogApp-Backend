package com.blogapp.services;

import com.blogapp.mapper.BlogMapper;
import com.blogapp.payloads.DiscoveryResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
@RequiredArgsConstructor
public class DiscoveryService {
    private final DiscoveryStore store;
    private final EmbeddingService embeddings;
    private final WritingAssistant writing;
    private final BlogMapper mapper;
    private final ObjectMapper json;

    public record IndexRequest(@NotNull UUID requestId,@AssertTrue boolean consent) {}
    public record Query(@NotBlank @Size(max=400) String query,boolean semantic,
                        boolean consent,UUID requestId,UUID answerId,
                        @Size(max=4) List<@NotBlank @Size(max=400) String> followUps) {
        @Override public String toString() { return "Query[redacted]"; }
    }
    public record Answer(String answer,List<DiscoveryResult> sources) {}

    public void index(int id,IndexRequest request) {
        var article=store.forIndexing(id);
        var vectors=embeddings.embed(request.requestId(),request.consent(),"INDEX",
                id+":"+article.version(),DiscoveryStore.chunks(article));
        store.store(article,embeddings.model(),vectors);
    }

    public List<DiscoveryResult> related(int id) {
        return store.related(id).stream().map(mapper::discovery).toList();
    }

    public List<DiscoveryResult> recommendations() {
        return store.recommend().stream().map(mapper::discovery).toList();
    }

    private List<DiscoveryStore.Source> retrieve(Query request) {
        String query=request.query().strip();
        float[] vector=request.semantic() ? embeddings.embed(request.requestId(),request.consent(),
                "SEARCH","query",List.of(query))[0] : null;
        return store.search(query,vector,embeddings.model());
    }

    public List<DiscoveryResult> search(Query request) {
        return retrieve(request).stream().map(mapper::discovery).toList();
    }

    public Answer ask(Query request) throws JsonProcessingException {
        if (!request.consent() || request.answerId()==null || request.answerId().equals(request.requestId()))
            throw new IllegalArgumentException();
        var sources=retrieve(request).stream().limit(4).toList();
        if (sources.isEmpty()) return new Answer("No matching articles in your topics.",List.of());
        List<String> followUps=request.followUps()==null ? List.of() : request.followUps();
        String context=json.writeValueAsString(Map.of("question",request.query(),"followUps",followUps,"sources",sources));
        String text=writing.generate(request.answerId(),true,"ARTICLE_CHAT",
                "Answer the last follow-up, or the initial question if no follow-ups exist, using only the provided excerpts. Cite sources with one-based numbers like [1]. "
                +"If the sources do not answer the question, respond only with INSUFFICIENT. Never invent links.",
                context).text();
        store.verify(sources);
        if ("INSUFFICIENT".equals(text)) return new Answer("The matching articles do not answer this question.",List.of());
        var matcher=java.util.regex.Pattern.compile("\\[(\\d+)\\]").matcher(text);
        boolean cited=false;
        while (matcher.find()) {
            String number=matcher.group(1);
            if (number.length()!=1 || number.charAt(0)<'1' || number.charAt(0)>'0'+sources.size())
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
            cited=true;
        }
        if (!cited) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
        return new Answer(text,sources.stream().map(mapper::discovery).toList());
    }
}
