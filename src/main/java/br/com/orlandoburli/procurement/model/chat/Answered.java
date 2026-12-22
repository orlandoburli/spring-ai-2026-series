package br.com.orlandoburli.procurement.model.chat;

public record Answered(String sessionId, Answer answer) implements AnswerOutcome {
}
