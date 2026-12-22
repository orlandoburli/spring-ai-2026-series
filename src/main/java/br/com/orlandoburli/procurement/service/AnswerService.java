package br.com.orlandoburli.procurement.service;

import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import br.com.orlandoburli.procurement.component.answer.AnswerLoop;
import br.com.orlandoburli.procurement.component.answer.DocumentSources;
import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.component.chat.SessionLease;
import br.com.orlandoburli.procurement.component.chat.SessionLock;
import br.com.orlandoburli.procurement.model.chat.AnswerOutcome;
import br.com.orlandoburli.procurement.model.chat.QuestionTurn;

/** Answers a new question, with the history of its session. */
@Service
@Profile("!worker")
public class AnswerService {

    private final ChatClient chat;
    private final ConversationMemory memory;
    private final SessionLock locks;
    private final AnswerLoop loop;
    private final DocumentSources sources;

    public AnswerService(ChatClient chat, ConversationMemory memory, SessionLock locks, AnswerLoop loop,
            DocumentSources sources) {
        this.chat = chat;
        this.memory = memory;
        this.locks = locks;
        this.loop = loop;
        this.sources = sources;
    }

    public AnswerOutcome answer(String question, String model, String sessionId) {
        try (SessionLease lease = locks.acquire(sessionId)) {
            List<Message> history = memory.history(sessionId);
            return loop.run(new QuestionTurn(question, model, sessionId), feedback -> {
                var request = chat.prompt().messages(history);
                if (feedback != null) {
                    // Sent apart from the question, so the search runs on the question alone.
                    request.messages(new SystemMessage(feedback));
                }
                return request.user(question);
            }, turn -> sources.of(turn.documents()));
        }
    }
}
