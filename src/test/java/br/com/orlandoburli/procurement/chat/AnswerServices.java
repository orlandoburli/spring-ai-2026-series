package br.com.orlandoburli.procurement.chat;

import static org.mockito.Mockito.mock;

import jakarta.validation.Validator;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.model.tool.ToolCallingManager;

import br.com.orlandoburli.procurement.tools.ToolsFixture;

final class AnswerServices {

    private AnswerServices() {
    }

    /** A service for tests that never pause on a tool call. */
    static AnswerService of(ChatClient chat, Validator validator, ConversationMemory memory, SessionLock locks) {
        return new AnswerService(chat, chat, validator, memory, locks, mock(PendingToolCalls.class),
                ToolCallingManager.builder().build(), ToolsFixture.contracts(), ToolsFixture.refresh());
    }

    static Answer answer(AnswerService service, String question, String model, String sessionId) {
        return ((AnswerOutcome.Answered) service.answer(question, model, sessionId)).answer();
    }
}
