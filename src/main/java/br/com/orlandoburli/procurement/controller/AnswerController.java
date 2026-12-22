package br.com.orlandoburli.procurement.controller;


import br.com.orlandoburli.procurement.model.chat.Answer;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.orlandoburli.procurement.component.chat.SessionIds;
import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.service.AnswerService;

/** Returns the whole answer as a record, whose citations were retrieved. */
@RestController
@Profile("!worker")
public class AnswerController {

    private final AnswerService answers;
    private final ModelProperties models;

    public AnswerController(AnswerService answers, ModelProperties models) {
        this.answers = answers;
        this.models = models;
    }

    @GetMapping("/answer")
    public Answer answer(@RequestParam String q, @RequestParam(required = false) @Nullable String model,
            @RequestHeader(name = SessionIds.HEADER, required = false) @Nullable String session,
            HttpServletResponse response) {
        String resolved = models.resolve(model);
        return answers.answer(q, resolved, SessionHeader.resolve(session, response));
    }
}
