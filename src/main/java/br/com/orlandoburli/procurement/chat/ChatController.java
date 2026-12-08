package br.com.orlandoburli.procurement.chat;

import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import reactor.core.publisher.Flux;

/**
 * Part 1: the smallest working ChatClient app.
 * The model answers from its training data only; grounding starts in part 3.
 */
@RestController
class ChatController {

    private final ChatClient chat;

    ChatController(ChatClient.Builder builder) {
        this.chat = builder
            .defaultSystem("You answer questions about Brazilian public procurement.")
            .build();
    }

    /** Streams the answer as server-sent events. */
    @GetMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    Flux<String> chat(@RequestParam String q) {
        return chat.prompt().user(q).stream().content();
    }

    /** Maps the answer onto a record. Part 2 adds validation and retries. */
    @GetMapping("/answer")
    Answer answer(@RequestParam String q) {
        return chat.prompt().user(q).call().entity(Answer.class);
    }

    record Answer(String text, List<String> sources) {
    }
}
