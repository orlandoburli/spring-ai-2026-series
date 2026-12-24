package br.com.orlandoburli.procurement.model.guard;

import org.jspecify.annotations.Nullable;

/**
 * A question as the question guards read it, with personal data already behind tokens.
 *
 * @param previous the question before this one, in a conversation
 */
public record IncomingQuestion(String text, @Nullable String previous) {
}
