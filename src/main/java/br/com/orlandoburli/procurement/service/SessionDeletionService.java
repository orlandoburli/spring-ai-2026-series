package br.com.orlandoburli.procurement.service;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.component.chat.SessionLock;
import br.com.orlandoburli.procurement.component.chat.SessionLease;
import br.com.orlandoburli.procurement.dao.PendingToolCalls;

/** Deletes a conversation when its owner asks, without waiting for it to expire. */
@Service
@Profile("!worker")
public class SessionDeletionService {

    private final ConversationMemory memory;
    private final SessionLock locks;
    private final PendingToolCalls pending;

    public SessionDeletionService(ConversationMemory memory, SessionLock locks, PendingToolCalls pending) {
        this.memory = memory;
        this.locks = locks;
        this.pending = pending;
    }

    public void delete(String sessionId) {
        try (SessionLease lease = locks.acquire(sessionId)) {
            pending.removeSession(sessionId);
            memory.sessions().delete(sessionId);
        }
    }
}
