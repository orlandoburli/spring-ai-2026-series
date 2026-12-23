package br.com.orlandoburli.procurement.service;

import static org.mockito.Mockito.mock;

import jakarta.validation.Validator;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.model.tool.ToolCallingManager;

import br.com.orlandoburli.procurement.component.answer.AnswerChecker;
import br.com.orlandoburli.procurement.component.answer.AnswerLoop;
import br.com.orlandoburli.procurement.component.answer.CitationMatcher;
import br.com.orlandoburli.procurement.component.answer.DocumentSources;
import br.com.orlandoburli.procurement.component.answer.EarlierToolCitations;
import br.com.orlandoburli.procurement.component.answer.ModelCaller;
import br.com.orlandoburli.procurement.component.answer.PauseHandler;
import br.com.orlandoburli.procurement.component.answer.PausedCallExecutor;
import br.com.orlandoburli.procurement.component.answer.ToolLoopInspector;
import br.com.orlandoburli.procurement.component.answer.ToolSources;
import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.component.chat.SessionLock;
import br.com.orlandoburli.procurement.dao.PendingToolCalls;
import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.Answered;
import br.com.orlandoburli.procurement.tool.RefreshTools;
import br.com.orlandoburli.procurement.tool.ToolsFixture;

/** Builds the services by hand, as the application context would. */
final class AnswerServices {

    private AnswerServices() {
    }

    static AnswerLoop loop(ConversationMemory memory, Validator validator, PendingToolCalls pending,
            RefreshTools refresh) {
        return new AnswerLoop(new ModelCaller(memory, refresh),
                new AnswerChecker(validator, new CitationMatcher()), new ToolLoopInspector(),
                new PauseHandler(pending), new ToolSources(), memory,
                new EarlierToolCitations(new CitationMatcher(), new ToolSources()));
    }

    /** A service for tests that never pause on a tool call. */
    static AnswerService of(ChatClient chat, Validator validator, ConversationMemory memory, SessionLock locks) {
        return new AnswerService(chat, memory, locks,
                loop(memory, validator, mock(PendingToolCalls.class), ToolsFixture.refresh()), new DocumentSources());
    }

    static DecisionService decisions(ChatClient resume, SessionLock locks, PendingToolCalls pending,
            ToolCallingManager manager, RefreshTools refresh, AnswerLoop loop) {
        var executor = new PausedCallExecutor(manager, ToolsFixture.contracts(), refresh);
        return new DecisionService(resume, locks, pending, executor, loop);
    }

    static Answer answer(AnswerService service, String question, String model, String sessionId) {
        return ((Answered) service.answer(question, model, sessionId)).answer();
    }
}
