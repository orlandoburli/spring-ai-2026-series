package br.com.orlandoburli.procurement.component.answer;

import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.Observation;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.component.guard.Guardrails;
import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.Citation;
import br.com.orlandoburli.procurement.model.guard.TokenMap;

/** Runs the answer guards, and the output filter over everything that leaves the app. */
@Component
@Profile("!worker")
public class OutputCheck {

    private final Guardrails guardrails;
    private final ObservationRegistry observations;

    public OutputCheck(Guardrails guardrails, ObservationRegistry observations) {
        this.observations = observations;
        this.guardrails = guardrails;
    }

    /** Reasons for the retry loop, or nothing. */
    public List<String> problems(Answer answer) {
        return Observation.createNotStarted("procurement.output.check", observations)
            .observe(() -> guardrails.answerGuards()
                .stream()
                .flatMap(guard -> guard.problems(answer).stream())
                .toList());
    }

    public Answer clean(Answer answer, TokenMap tokens) {
        String caveat = answer.caveat();
        List<Citation> citations = answer.citations()
            .stream()
            .map(c -> new Citation(clean(c.document(), tokens), clean(c.reference(), tokens)))
            .toList();
        return new Answer(clean(answer.text(), tokens), citations, answer.confidence(),
                caveat == null ? null : clean(caveat, tokens));
    }

    public String clean(String text, TokenMap tokens) {
        return guardrails.outputFilter().apply(text, tokens);
    }
}
