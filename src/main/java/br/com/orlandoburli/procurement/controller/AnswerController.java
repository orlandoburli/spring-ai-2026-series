package br.com.orlandoburli.procurement.controller;

import java.util.List;

import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.orlandoburli.procurement.component.chat.SessionIds;
import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.model.chat.AnswerOutcome;
import br.com.orlandoburli.procurement.model.chat.Answered;
import br.com.orlandoburli.procurement.model.chat.Decisions;
import br.com.orlandoburli.procurement.model.chat.Paused;
import br.com.orlandoburli.procurement.service.AnswerService;
import br.com.orlandoburli.procurement.service.DecisionService;

/**
 * Returns a validated record whose citations were retrieved, or 202 with the tool calls
 * that wait for a decision.
 */
@RestController
@Profile("!worker")
public class AnswerController {

    private final AnswerService answers;
    private final DecisionService decisions;
    private final ModelProperties models;

    public AnswerController(AnswerService answers, DecisionService decisions, ModelProperties models) {
        this.answers = answers;
        this.decisions = decisions;
        this.models = models;
    }

    @GetMapping("/answer")
    public ResponseEntity<Object> answer(@RequestParam String q, @RequestParam(required = false) @Nullable String model,
            @RequestHeader(name = SessionIds.HEADER, required = false) @Nullable String session,
            HttpServletResponse response) {
        String resolved = models.resolve(model);
        return respond(answers.answer(q, resolved, SessionHeader.resolve(session, response)), response);
    }

    /** One decision for each paused call. The conversation is the one that paused. */
    @PostMapping("/answer/pending/{id}/decisions")
    public ResponseEntity<Object> decide(@PathVariable String id, @RequestBody Decisions body,
            HttpServletResponse response) {
        return respond(decisions.decide(id, body.decisions() == null ? List.of() : body.decisions()), response);
    }

    private static ResponseEntity<Object> respond(AnswerOutcome outcome, HttpServletResponse response) {
        return switch (outcome) {
            case Answered answered -> {
                response.setHeader(SessionIds.HEADER, answered.sessionId());
                yield ResponseEntity.ok(answered.answer());
            }
            case Paused paused -> {
                response.setHeader(SessionIds.HEADER, paused.sessionId());
                yield ResponseEntity.accepted().body(paused.pending());
            }
        };
    }
}
