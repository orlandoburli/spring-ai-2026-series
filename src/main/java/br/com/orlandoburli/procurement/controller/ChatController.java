package br.com.orlandoburli.procurement.controller;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import br.com.orlandoburli.procurement.config.ModelProperties;

/** Streams an answer, from the documents in pgvector, as server-sent events. */
@RestController
@Profile("!worker")
public class ChatController {

    private final ChatClient chat;
    private final ModelProperties models;

    public ChatController(ChatClient chat, ModelProperties models) {
        this.chat = chat;
        this.models = models;
    }

    @GetMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chat(@RequestParam String q, @RequestParam(required = false) @Nullable String model) {
        return chat.prompt()
            .user(q)
            .options(ChatOptions.builder().model(models.resolve(model)))
            .stream()
            .content();
    }
}
