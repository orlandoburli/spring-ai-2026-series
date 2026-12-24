package br.com.orlandoburli.procurement.component.guard;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.Confidence;
import br.com.orlandoburli.procurement.model.guard.TokenMap;

import static org.assertj.core.api.Assertions.assertThat;

class GuardrailsTests {

    @Test
    void appliesTheFiltersOfAChainInOrder() {
        TextFilter chain = TextFilter.chain(TextFilter.ofText(text -> text + "a"), (text, tokens) -> text + "b");

        assertThat(chain.apply("-", new TokenMap())).isEqualTo("-ab");
    }

    @Test
    void stopsAtTheFirstQuestionGuardThatAnswers() {
        var fixed = new Answer("no", List.of(), Confidence.LOW, null);
        QuestionGuard answers = question -> Optional.of(fixed);
        QuestionGuard unreachable = question -> {
            throw new AssertionError("a later guard ran");
        };
        var guardrails = new Guardrails(TextFilter.chain(), List.of(answers, unreachable), TextFilter.chain(),
                List.of(), TextFilter.chain());

        assertThat(new InputGuard(guardrails).screen("hi", List.of()).refusal()).isSameAs(fixed);
    }
}
