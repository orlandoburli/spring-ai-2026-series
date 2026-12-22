package br.com.orlandoburli.procurement.controller;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import br.com.orlandoburli.procurement.model.chat.Answer;

/**
 * Part 1: the smallest working ChatClient app.
 * The model answers from its training data only; grounding starts in part 3.
 */
@RestController
@Profile("!worker")
public class ChatController {

    private final ChatClient chat;

    public ChatController(ChatClient.Builder builder) {
        this.chat = builder
            .defaultSystem("You answer questions about Brazilian public procurement.")
            .build();
    }

    /** Streams the answer as server-sent events. */
    @GetMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chat(@RequestParam String q) {
        return chat.prompt().user(q).stream().content();
    }

    /** Maps the answer onto a record. Part 2 adds validation and retries. */
    @GetMapping("/answer")
    public @Nullable Answer answer(@RequestParam String q) {
        return chat.prompt().user(q).call().entity(Answer.class);
    }
}
