package com.blogapp.services;

import com.blogapp.security.Ownership;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
public class EmbeddingService {
    private final AiSettings config;
    private final AiLedger ledger;
    private final ObjectMapper json;

    private record Row(int index, float[] embedding) {}
    private record Usage(int total_tokens) {}
    private record Response(List<Row> data, Usage usage) {}

    public String model() {
        return config.getEmbeddingModel();
    }

    // Normalize once so the fallback dot product has the same ranking as cosine similarity.
    private float[] unit(float[] values) {
        if (values.length==0 || values.length>4096) throw new IllegalArgumentException();
        double norm=0;
        for (float v:values) norm+=(double)v*v;
        if (!Double.isFinite(norm) || norm==0) throw new IllegalArgumentException();
        norm=Math.sqrt(norm);
        for (int i=0;i<values.length;i++) values[i]/=norm;
        return values;
    }

    public float[][] embed(UUID id,boolean consent,String operation,String context,List<String> texts) {
        if (!consent || id==null) throw new IllegalArgumentException();
        if (!config.embeddingsEnabled()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        int user=Ownership.current().getId();
        String input;
        try {
            input=json.writeValueAsString(List.of(config.getBaseUrl(),model(),context,texts));
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException();
        }
        var reservation=ledger.reserve(user,id,operation,input);
        try {
            if (!reservation.fresh()) return json.readValue(reservation.result(),float[][].class);
            var result=WritingAssistant.client().baseUrl(config.getBaseUrl()).build().post()
                    .uri("/v1/embeddings").headers(h->h.setBearerAuth(WritingAssistant.key(config)))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("model",model(),"input",texts,"encoding_format","float"))
                    .retrieve().body(Response.class);
            if (result==null || result.data().size()!=texts.size()) throw new IllegalStateException();
            float[][] vectors=new float[texts.size()][];
            int dimensions=result.data().getFirst().embedding().length;
            for (var row:result.data()) {
                if (vectors[row.index()]!=null || row.embedding().length!=dimensions) throw new IllegalStateException();
                vectors[row.index()]=unit(row.embedding());
            }
            int tokens=result.usage()==null ? 0 : Math.max(0,result.usage().total_tokens());
            var price=config.getUsdPerMillionEmbeddingTokens();
            ledger.complete(user,id,json.writeValueAsString(vectors),tokens,
                    price==null || tokens==0 ? null : price.multiply(BigDecimal.valueOf(tokens)).movePointLeft(6));
            return vectors;
        } catch (RuntimeException | JsonProcessingException ex) {
            if (reservation.fresh()) ledger.fail(user,id);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
        }
    }
}
