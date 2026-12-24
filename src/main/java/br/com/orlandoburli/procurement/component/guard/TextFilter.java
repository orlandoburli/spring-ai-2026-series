package br.com.orlandoburli.procurement.component.guard;

import java.util.Arrays;
import java.util.function.UnaryOperator;

import br.com.orlandoburli.procurement.model.guard.TokenMap;

/** One rewrite of a text: a redaction, a screen, a mask. */
@FunctionalInterface
public interface TextFilter {

    String apply(String text, TokenMap tokens);

    default TextFilter andThen(TextFilter next) {
        return (text, tokens) -> next.apply(apply(text, tokens), tokens);
    }

    /** The filters, applied in the order given. */
    static TextFilter chain(TextFilter... filters) {
        return Arrays.stream(filters).reduce((text, tokens) -> text, TextFilter::andThen);
    }

    /** For a rewrite that has no use for the tokens. */
    static TextFilter ofText(UnaryOperator<String> rewrite) {
        return (text, tokens) -> rewrite.apply(text);
    }
}
