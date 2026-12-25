package br.com.orlandoburli.procurement.controller;

import br.com.orlandoburli.procurement.service.QuestionMeter;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import br.com.orlandoburli.procurement.component.chat.SessionIds;
import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.service.ChatStreamService;

/** Streams an answer, from the documents in pgvector, as server-sent events. */
@RestController
@Profile("!worker")
public class ChatController {

    private final ChatStreamService stream;
    private final ModelProperties models;
    private final QuestionMeter meter;

    public ChatController(ChatStreamService stream, ModelProperties models, QuestionMeter meter) {
        this.meter = meter;
        this.stream = stream;
        this.models = models;
    }

    @GetMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chat(@RequestParam String q, @RequestParam(required = false) @Nullable String model,
            @RequestHeader(name = SessionIds.HEADER, required = false) @Nullable String session,
            HttpServletResponse response) {
        String resolved = models.resolve(model);
        String sessionId = SessionHeader.resolve(session, response);
        return meter.measure(sessionId, stream.stream(q, resolved, sessionId));
    }
}
