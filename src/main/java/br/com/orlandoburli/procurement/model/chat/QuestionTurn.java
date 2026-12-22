package br.com.orlandoburli.procurement.model.chat;

/** The question a turn is about, however many requests it takes. */
public record QuestionTurn(String question, String model, String sessionId) {
}
