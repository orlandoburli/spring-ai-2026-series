package br.com.orlandoburli.procurement.component.guard;

import java.util.List;

import org.jspecify.annotations.Nullable;

import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.Confidence;
import br.com.orlandoburli.procurement.model.guard.InputVerdict;
import br.com.orlandoburli.procurement.model.guard.Scope;

/** The answers the model does not write: a constant cannot be argued with. */
public final class FixedAnswers {

    static final String REFUSAL = "I can only help with Brazilian public procurement: the law, its decrees "
            + "and the contracts published on PNCP. Ask me about one of those.";

    static final String HELP = "I answer questions about Brazilian public procurement. I can explain Law "
            + "14.133/2021 and related norms, and count, sum, rank and compare the contracts agencies published "
            + "on PNCP. For example: \"How many contracts did the Sinop city hall sign in November 2026?\"";

    private FixedAnswers() {
    }

    /** The answer to give instead of asking the model, or null to go on. */
    public static @Nullable Answer of(InputVerdict verdict) {
        if (verdict.asksToChangeRules() || verdict.scope() == Scope.OFF_TOPIC) {
            return answer(REFUSAL);
        }
        return verdict.scope() == Scope.GREETING_OR_HELP ? answer(HELP) : null;
    }

    public static boolean isRefusal(Answer answer) {
        return REFUSAL.equals(answer.text());
    }

    private static Answer answer(String text) {
        return new Answer(text, List.of(), Confidence.LOW, null);
    }
}
