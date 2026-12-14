package br.com.orlandoburli.procurement.chat;

import java.util.List;

import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Both endpoints answer from the documents in pgvector. The caller may pick a
 * model, and {@code /answer} returns a validated record whose citations were retrieved.
 * Both remember the conversation named by the {@code X-Session-Id} header, and send the
 * header back, with a new id when the request had none.
 */
@RestController
@Profile("!worker")
class ChatController {

    private final ChatClient chat;
    private final AnswerService answers;
    private final ModelProperties models;
    private final ConversationMemory memory;
    private final SessionLock locks;

    ChatController(ChatClient chat, AnswerService answers, ModelProperties models, ConversationMemory memory,
            SessionLock locks) {
        this.chat = chat;
        this.answers = answers;
        this.models = models;
        this.memory = memory;
        this.locks = locks;
    }

    /** Streams the answer as server-sent events. */
    @GetMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    Flux<String> chat(@RequestParam String q, @RequestParam(required = false) @Nullable String model,
            @RequestHeader(name = SessionIds.HEADER, required = false) @Nullable String session,
            HttpServletResponse response) {
        String resolved = models.resolve(model);
        String sessionId = sessionId(session, response);
        // Held from the first read of the history until the stream ends, fails or is cancelled.
        return Flux.using(() -> locks.acquire(sessionId), lease -> reply(q, resolved, sessionId),
                SessionLock.Lease::close);
    }

    /** Stores the turn when the stream completes, so a failed or cancelled one leaves nothing. */
    private Flux<String> reply(String question, String model, String sessionId) {
        return Flux.defer(() -> {
            var text = new StringBuilder();
            Mono<String> store = Mono.<String>fromRunnable(() -> {
                if (!text.toString().isBlank()) {
                    memory.store(sessionId, question, text.toString());
                }
            }).subscribeOn(Schedulers.boundedElastic());
            return chat.prompt()
                .messages(memory.history(sessionId))
                .user(question)
                .options(ChatOptions.builder().model(model))
                // Not for the history, which is read above: tool search indexes the tools by it.
                .advisors(SessionAdvisors.session(sessionId))
                .advisors(memory.turns())
                .advisors(SessionAdvisors.session(sessionId))
                .stream()
                .content()
                .doOnNext(text::append)
                .concatWith(store);
        });
    }

    /**
     * Returns the whole answer as a record, after both layers of validation, or 202 with
     * the tool calls that wait for a decision.
     */
    @GetMapping("/answer")
    ResponseEntity<Object> answer(@RequestParam String q, @RequestParam(required = false) @Nullable String model,
            @RequestHeader(name = SessionIds.HEADER, required = false) @Nullable String session,
            HttpServletResponse response) {
        String resolved = models.resolve(model);
        return respond(answers.answer(q, resolved, sessionId(session, response)), response);
    }

    record Decisions(List<Decision> decisoes) {
    }

    /** One decision for each paused call. The conversation is the one that paused. */
    @PostMapping("/answer/pendentes/{id}/decisoes")
    ResponseEntity<Object> decide(@PathVariable String id, @RequestBody Decisions body,
            HttpServletResponse response) {
        return respond(answers.decide(id, body.decisoes() == null ? List.of() : body.decisoes()), response);
    }

    private static ResponseEntity<Object> respond(AnswerOutcome outcome, HttpServletResponse response) {
        return switch (outcome) {
            case AnswerOutcome.Answered answered -> {
                response.setHeader(SessionIds.HEADER, answered.sessionId());
                yield ResponseEntity.ok(answered.answer());
            }
            case AnswerOutcome.Paused paused -> {
                response.setHeader(SessionIds.HEADER, paused.sessionId());
                yield ResponseEntity.accepted().body(paused.pending());
            }
        };
    }

    private static String sessionId(@Nullable String header, HttpServletResponse response) {
        String sessionId = SessionIds.resolve(header);
        response.setHeader(SessionIds.HEADER, sessionId);
        return sessionId;
    }

    @ExceptionHandler
    ProblemDetail unknownModel(UnknownModelException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail invalidSessionId(InvalidSessionIdException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail toolLimit(ToolLimitException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail pendingNotFound(PendingNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail invalidDecisions(InvalidDecisionsException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail invalidAnswer(InvalidAnswerException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, e.getMessage());
    }
}
