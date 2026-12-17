package com.blogapp.services;

import com.blogapp.exceptions.AiProviderException;
import com.blogapp.payloads.WritingRequest;
import com.blogapp.payloads.WritingSuggestion;
import com.blogapp.security.Ownership;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

@Service
@RequiredArgsConstructor
public class WritingAssistant {
    private final AiSettings config;
    private final AiLedger ledger;
    private final OpenAiProvider provider;
    private final WritingPolicy policy;
    private final ObjectMapper json;

    public record Status(boolean enabled, String provider, String model, int remaining, int dailyLimit,
                         boolean images, boolean embeddings, List<AiLedger.Entry> history) {}

    public void verifyModel() {
        provider.verifyModel(config.getModel());
    }

    public Status status() {
        int user=Ownership.current().getId();
        boolean enabled=provider.available();
        return new Status(enabled,enabled ? URI.create(config.getBaseUrl()).getHost() : "",
                enabled ? config.getModel() : "",ledger.remaining(user),config.limitFor(user),
                enabled && config.getImageModel()!=null && !config.getImageModel().isBlank(),
                enabled && config.embeddingsEnabled(),ledger.recent(user));
    }

    public WritingSuggestion suggest(WritingRequest request) {
        var plan=policy.plan(request);
        try {
            // The fingerprint also covers the surrounding text, which never goes to the model on selection edits.
            return execute(request.requestId(),request.consent(),request.task().name(),plan.instruction(),
                    plan.input(),json.writeValueAsString(request),text->policy.validate(request,plan,text));
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException();
        }
    }

    public WritingSuggestion generate(UUID id,boolean consent,String task,String instruction,String input) {
        return execute(id,consent,task,instruction,input,input,UnaryOperator.identity());
    }

    private WritingSuggestion execute(UUID id,boolean consent,String task,String instruction,String input,
                                      String fingerprint,UnaryOperator<String> validate) {
        int user=Ownership.current().getId();
        if (!consent) throw new IllegalArgumentException();
        if (!provider.available()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        var reservation=ledger.reserve(user,id,task,fingerprint);
        if (!reservation.fresh()) return new WritingSuggestion(reservation.result(),ledger.remaining(user));
        int tokens=0;
        try {
            var answer=provider.complete(instruction,input);
            tokens=answer.tokens();
            if (answer.truncated() || answer.text()==null || answer.text().isBlank() || answer.text().length()>10000)
                throw AiProviderException.upstream(502);
            String text=validate.apply(answer.text());
            var price=config.getUsdPerMillionTokens();
            ledger.complete(user,id,text,tokens,price==null || tokens==0 ? null :
                    price.multiply(BigDecimal.valueOf(tokens)).movePointLeft(6));
            return new WritingSuggestion(text,ledger.remaining(user));
        } catch (RuntimeException e) {
            ledger.fail(user,id,tokens);
            throw AiProviderException.sanitized(e);
        }
    }
}
