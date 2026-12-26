package br.com.orlandoburli.procurement.controller;

import br.com.orlandoburli.procurement.component.chat.SessionIds;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.Nullable;

import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.model.chat.AnswerOutcome;
import br.com.orlandoburli.procurement.model.chat.AskResponseV2;
import br.com.orlandoburli.procurement.model.chat.Decisions;
import br.com.orlandoburli.procurement.model.cost.Metered;
import br.com.orlandoburli.procurement.service.AskService;

/** The JSON API. No API-Version header means version 1. */
@RestController
@Profile("!worker")
public class AskController {

    private final AskService asks;
    private final ModelProperties models;

    public AskController(AskService asks, ModelProperties models) {
        this.asks = asks;
        this.models = models;
    }

    @GetMapping(value = "/answer", version = "1")
    public ResponseEntity<Object> answerV1(@RequestParam String q, @RequestParam(required = false) @Nullable String model,
            @RequestHeader(name = SessionIds.HEADER, required = false) @Nullable String session,
            HttpServletResponse response) {
        return AskResponses.v1(ask(q, model, session, response).result(), response);
    }

    @GetMapping(value = "/answer", version = "2+")
    public ResponseEntity<AskResponseV2> answerV2(@RequestParam String q,
            @RequestParam(required = false) @Nullable String model,
            @RequestHeader(name = SessionIds.HEADER, required = false) @Nullable String session,
            HttpServletResponse response) {
        return AskResponses.v2(ask(q, model, session, response), response);
    }

    /** One decision for each paused call. The conversation is the one that paused. */
    @PostMapping(value = "/answer/pending/{id}/decisions", version = "1")
    public ResponseEntity<Object> decideV1(@PathVariable String id, @RequestBody Decisions body,
            HttpServletResponse response) {
        return AskResponses.v1(decide(id, body).result(), response);
    }

    @PostMapping(value = "/answer/pending/{id}/decisions", version = "2+")
    public ResponseEntity<AskResponseV2> decideV2(@PathVariable String id, @RequestBody Decisions body,
            HttpServletResponse response) {
        return AskResponses.v2(decide(id, body), response);
    }

    private Metered<AnswerOutcome> ask(String question, @Nullable String model, @Nullable String session,
            HttpServletResponse response) {
        return asks.answer(question, models.resolve(model), SessionHeader.resolve(session, response));
    }

    private Metered<AnswerOutcome> decide(String id, Decisions body) {
        return asks.decide(id, body.decisions() == null ? List.of() : body.decisions());
    }
}
