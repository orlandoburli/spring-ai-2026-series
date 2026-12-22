package br.com.orlandoburli.procurement.model.chat;

import java.util.List;

/** The body of the 202 response. */
public record PendingDecision(String pendingId, List<PendingCallView> calls) {
}
