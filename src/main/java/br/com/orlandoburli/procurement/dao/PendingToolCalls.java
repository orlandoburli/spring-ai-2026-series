package br.com.orlandoburli.procurement.dao;

import java.util.Optional;

import br.com.orlandoburli.procurement.model.chat.PendingCalls;

/** Where a paused conversation waits for its decision. */
public interface PendingToolCalls {

    String save(PendingCalls pending);

    /** The paused conversation, unless it was already decided or has expired. */
    Optional<PendingCalls> find(String id);

    /** True for the one caller that removed it, so a call cannot run twice. */
    boolean remove(String id);

    /** Forgets what a deleted session was waiting on. */
    void removeSession(String sessionId);
}
