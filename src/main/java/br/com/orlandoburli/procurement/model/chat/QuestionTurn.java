package br.com.orlandoburli.procurement.model.chat;

import br.com.orlandoburli.procurement.model.guard.TokenMap;

/**
 * The question a turn is about, however many requests it takes.
 *
 * @param question with personal data behind the tokens of {@code tokens}
 */
public record QuestionTurn(String question, String model, String sessionId, TokenMap tokens) {
}
