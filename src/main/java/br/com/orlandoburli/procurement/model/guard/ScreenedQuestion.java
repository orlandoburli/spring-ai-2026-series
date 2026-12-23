package br.com.orlandoburli.procurement.model.guard;

import org.jspecify.annotations.Nullable;

import br.com.orlandoburli.procurement.model.chat.Answer;

/**
 * A question after the input guard.
 *
 * @param question with personal data replaced by tokens
 * @param tokens the real values, for this request only
 * @param refusal the fixed answer to give instead of asking the model, or null
 */
public record ScreenedQuestion(String question, TokenMap tokens, @Nullable Answer refusal) {
}
