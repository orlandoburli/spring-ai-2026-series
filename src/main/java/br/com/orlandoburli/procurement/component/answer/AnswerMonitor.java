package br.com.orlandoburli.procurement.component.answer;

import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.MeterRegistry;

import br.com.orlandoburli.procurement.component.judge.AnswerSampler;
import br.com.orlandoburli.procurement.exception.InvalidAnswerException;
import br.com.orlandoburli.procurement.model.chat.TurnLog;

/** Counts the replies the checks reject, and offers the accepted ones to the judge. */
@Component
@Profile("!worker")
public class AnswerMonitor {

    private final MeterRegistry meters;
    private final AnswerSampler sampler;

    public AnswerMonitor(MeterRegistry meters, AnswerSampler sampler) {
        this.meters = meters;
        this.sampler = sampler;
    }

    /** The reason is unreadable, citation, schema or output. */
    void rejected(String reason) {
        meters.counter("procurement.answer.rejected", "reason", reason).increment();
    }

    static String reason(List<String> problems) {
        if (problems.contains(InvalidAnswerException.UNREADABLE)) {
            return "unreadable";
        }
        return problems.stream().anyMatch(p -> p.startsWith("citation") || p.contains("no citations"))
                ? "citation"
                : "schema";
    }

    void accepted(String question, TurnLog seen, String answer) {
        sampler.offer(question, seen, answer);
    }
}
