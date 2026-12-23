package br.com.orlandoburli.procurement.service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import br.com.orlandoburli.procurement.dao.PendingToolCalls;
import br.com.orlandoburli.procurement.model.chat.PendingCalls;

/** The table, in memory. */
final class InMemoryPending implements PendingToolCalls {

    final Map<String, PendingCalls> rows = new HashMap<>();

    @Override
    public String save(PendingCalls pending) {
        String id = "p" + rows.size();
        rows.put(id, pending);
        return id;
    }

    @Override
    public Optional<PendingCalls> find(String id) {
        return Optional.ofNullable(rows.get(id));
    }

    @Override
    public boolean remove(String id) {
        return rows.remove(id) != null;
    }

    @Override
    public void removeSession(String sessionId) {
        rows.values().removeIf(row -> row.sessionId().equals(sessionId));
    }
}
