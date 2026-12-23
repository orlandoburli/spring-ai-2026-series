package br.com.orlandoburli.procurement.service;

import br.com.orlandoburli.procurement.component.guard.InputGuard;
import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.Answered;
import br.com.orlandoburli.procurement.model.guard.ScreenedQuestion;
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
    private final InputGuard guard;

    public AnswerService(ChatClient chat, ConversationMemory memory, SessionLock locks, AnswerLoop loop,
            DocumentSources sources, InputGuard guard) {
        this.chat = chat;
        this.memory = memory;
        this.locks = locks;
        this.loop = loop;
        this.sources = sources;
        this.guard = guard;
    }

    public AnswerOutcome answer(String question, String model, String sessionId) {
        try (SessionLease lease = locks.acquire(sessionId)) {
            List<Message> history = memory.history(sessionId);
            ScreenedQuestion screened = guard.screen(question, history);
            Answer refusal = screened.refusal();
            if (refusal != null) {
                // Nothing is searched, run or stored for it.
                return new Answered(sessionId, refusal);
            }
            var turn = new QuestionTurn(screened.question(), model, sessionId, screened.tokens());
            return loop.run(turn, feedback -> {
                var request = chat.prompt().messages(history);
                if (feedback != null) {
                    // Sent apart from the question, so the search runs on the question alone.
                    request.messages(new SystemMessage(feedback));
                }
                return request.user(user -> user.text("{question}").param("question", screened.question()));
            }, seen -> sources.of(seen.documents()));
        }
    }
}
