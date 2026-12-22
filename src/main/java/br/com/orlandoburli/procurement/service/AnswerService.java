package br.com.orlandoburli.procurement.service;


import br.com.orlandoburli.procurement.model.chat.Answer;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import br.com.orlandoburli.procurement.component.answer.AnswerLoop;
import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.component.chat.SessionLease;
import br.com.orlandoburli.procurement.component.chat.SessionLock;

/** Answers a new question, with the history of its session. */
@Service
@Profile("!worker")
public class AnswerService {

    private final ConversationMemory memory;
    private final SessionLock locks;
    private final AnswerLoop loop;

    public AnswerService(ConversationMemory memory, SessionLock locks, AnswerLoop loop) {
        this.memory = memory;
        this.locks = locks;
        this.loop = loop;
    }

    public Answer answer(String question, String model, String sessionId) {
        try (SessionLease lease = locks.acquire(sessionId)) {
            Answer answer = loop.run(question, memory.history(sessionId), model, sessionId);
            memory.store(sessionId, question, answer.text());
            return answer;
        }
    }
}
