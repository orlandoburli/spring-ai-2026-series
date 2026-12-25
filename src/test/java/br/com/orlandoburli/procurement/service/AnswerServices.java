package br.com.orlandoburli.procurement.service;

import io.micrometer.observation.ObservationRegistry;
import br.com.orlandoburli.procurement.component.answer.OutputCheck;
import br.com.orlandoburli.procurement.component.guard.GuardedTools;
import br.com.orlandoburli.procurement.component.guard.Guardrails;
import br.com.orlandoburli.procurement.component.guard.InputGuard;
import br.com.orlandoburli.procurement.component.guard.LlmQuestionClassifier;
import br.com.orlandoburli.procurement.component.guard.TokenVault;
import static org.mockito.Mockito.mock;

import jakarta.validation.Validator;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.model.tool.ToolCallingManager;

import br.com.orlandoburli.procurement.component.answer.AnswerChecker;
import br.com.orlandoburli.procurement.component.answer.AnswerLoop;
import br.com.orlandoburli.procurement.component.answer.AnswerMonitor;
import br.com.orlandoburli.procurement.component.answer.CitationMatcher;
import br.com.orlandoburli.procurement.component.answer.DocumentSources;
import br.com.orlandoburli.procurement.component.answer.EarlierToolCitations;
import br.com.orlandoburli.procurement.component.answer.AnswerRequest;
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

    static final TokenVault VAULT = new TokenVault();

    /** A guard whose classifier lets every question through. */
    static final Guardrails GUARDS = Guardrails.standard((question, previous) -> LlmQuestionClassifier.allow("test"));

    static final InputGuard OPEN = new InputGuard(GUARDS);

    static final OutputCheck OUTPUT = new OutputCheck(GUARDS, ObservationRegistry.NOOP);

    private AnswerServices() {
    }

    static AnswerLoop loop(ConversationMemory memory, Validator validator, PendingToolCalls pending,
            RefreshTools refresh) {
        return new AnswerLoop(new AnswerRequest(memory, refresh, new GuardedTools(GUARDS)),
                new AnswerChecker(validator, new CitationMatcher()), new ToolLoopInspector(),
                new PauseHandler(pending, VAULT), new ToolSources(), memory,
                new EarlierToolCitations(new CitationMatcher(), new ToolSources()), OUTPUT, mock(AnswerMonitor.class));
    }

    /** A service for tests that never pause on a tool call. */
    static AnswerService of(ChatClient chat, Validator validator, ConversationMemory memory, SessionLock locks) {
        return new AnswerService(chat, memory, locks,
                loop(memory, validator, mock(PendingToolCalls.class), ToolsFixture.refresh()), new DocumentSources(), OPEN);
    }

    static DecisionService decisions(ChatClient resume, SessionLock locks, PendingToolCalls pending,
            ToolCallingManager manager, RefreshTools refresh, AnswerLoop loop) {
        var executor = new PausedCallExecutor(manager, ToolsFixture.contracts(), refresh,
                new GuardedTools(GUARDS));
        return new DecisionService(resume, locks, pending, executor, loop, VAULT);
    }

    static Answer answer(AnswerService service, String question, String model, String sessionId) {
        return ((Answered) service.answer(question, model, sessionId)).answer();
    }
}
