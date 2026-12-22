package br.com.orlandoburli.procurement.service;

import jakarta.validation.Validator;

import org.springframework.ai.chat.client.ChatClient;

import br.com.orlandoburli.procurement.component.answer.AnswerChecker;
import br.com.orlandoburli.procurement.component.answer.AnswerLoop;
import br.com.orlandoburli.procurement.component.answer.CitationMatcher;
import br.com.orlandoburli.procurement.component.answer.DocumentSources;
import br.com.orlandoburli.procurement.component.answer.ModelCaller;
import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.component.chat.SessionLock;
import br.com.orlandoburli.procurement.model.chat.Answer;

/** Builds the services by hand, as the application context would. */
final class AnswerServices {

    private AnswerServices() {
    }

    static AnswerService of(ChatClient chat, Validator validator, ConversationMemory memory, SessionLock locks) {
        var checker = new AnswerChecker(validator, new CitationMatcher(), new DocumentSources());
        return new AnswerService(memory, locks, new AnswerLoop(new ModelCaller(chat, memory), checker));
    }

    static Answer answer(AnswerService service, String question, String model, String sessionId) {
        return service.answer(question, model, sessionId);
    }
}
