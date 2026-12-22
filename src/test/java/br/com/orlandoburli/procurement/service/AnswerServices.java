package br.com.orlandoburli.procurement.service;

import jakarta.validation.Validator;

import org.springframework.ai.chat.client.ChatClient;

import br.com.orlandoburli.procurement.component.answer.AnswerChecker;
import br.com.orlandoburli.procurement.component.answer.CitationMatcher;
import br.com.orlandoburli.procurement.component.answer.DocumentSources;
import br.com.orlandoburli.procurement.component.answer.ModelCaller;

/** Builds the services by hand, as the application context would. */
final class AnswerServices {

    private AnswerServices() {
    }

    static AnswerService of(ChatClient chat, Validator validator) {
        var checker = new AnswerChecker(validator, new CitationMatcher(), new DocumentSources());
        return new AnswerService(new ModelCaller(chat), checker);
    }
}
