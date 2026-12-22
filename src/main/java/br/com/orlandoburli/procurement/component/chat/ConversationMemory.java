package br.com.orlandoburli.procurement.component.chat;

import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionTurnAdvisor;

/**
 * What both endpoints do with a session: read its history, run the call inside
 * {@link #turns()}, which creates and compacts the session, and store the turn once there
 * is a reply.
 *
 * <p>Spring AI's {@code SessionMemoryAdvisor} is not used: it stores the question before
 * the model is called, and a call that fails would leave it in the log without a reply.
 */
public record ConversationMemory(SessionService sessions, SessionTurnAdvisor turns) {

    public List<Message> history(String sessionId) {
        return sessions.getActiveMessages(sessionId);
    }

    public void store(String sessionId, String question, String reply) {
        store(sessionId, question, List.of(), reply);
    }

    /** The turn of an accepted answer: the question, the tool calls and results, the reply. */
    public void store(String sessionId, String question, List<Message> toolExchange, String reply) {
        sessions.appendMessage(sessionId, new UserMessage(question));
        toolExchange.forEach(message -> sessions.appendMessage(sessionId, message));
        sessions.appendMessage(sessionId, new AssistantMessage(reply));
    }
}
