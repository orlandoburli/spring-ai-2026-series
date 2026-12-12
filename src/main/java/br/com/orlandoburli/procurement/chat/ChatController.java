package br.com.orlandoburli.procurement.chat;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import reactor.core.publisher.Flux;

/**
 * Part 3: both endpoints answer from the documents in pgvector. The caller may pick a
 * model, and {@code /answer} returns a validated record whose citations were retrieved.
 */
@RestController
@Profile("!worker")
class ChatController {

    private final ChatClient chat;
    private final AnswerService answers;
    private final ModelProperties models;

    ChatController(ChatClient chat, AnswerService answers, ModelProperties models) {
        this.chat = chat;
        this.answers = answers;
        this.models = models;
    }

    /** Streams the answer as server-sent events. */
    @GetMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    Flux<String> chat(@RequestParam String q, @RequestParam(required = false) @Nullable String model) {
        return chat.prompt()
            .user(q)
            .options(ChatOptions.builder().model(models.resolve(model)))
            .stream()
            .content();
    }

    /** Returns the whole answer as a record, after both layers of validation. */
    @GetMapping("/answer")
    Answer answer(@RequestParam String q, @RequestParam(required = false) @Nullable String model) {
        return answers.answer(q, models.resolve(model));
    }

    @ExceptionHandler
    ProblemDetail unknownModel(UnknownModelException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail invalidAnswer(InvalidAnswerException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, e.getMessage());
    }
}
