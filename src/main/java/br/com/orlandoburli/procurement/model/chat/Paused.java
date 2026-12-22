package br.com.orlandoburli.procurement.model.chat;

public record Paused(String sessionId, PendingDecision pending) implements AnswerOutcome {
}
