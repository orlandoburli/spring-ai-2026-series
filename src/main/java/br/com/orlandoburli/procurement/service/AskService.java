package br.com.orlandoburli.procurement.service;

import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import br.com.orlandoburli.procurement.model.chat.AnswerOutcome;
import br.com.orlandoburli.procurement.model.chat.Decision;
import br.com.orlandoburli.procurement.model.cost.Metered;

/** A question or a decision, metered. */
@Service
@Profile("!worker")
public class AskService {

    private final AnswerService answers;
    private final DecisionService decisions;
    private final QuestionMeter meter;

    public AskService(AnswerService answers, DecisionService decisions, QuestionMeter meter) {
        this.answers = answers;
        this.decisions = decisions;
        this.meter = meter;
    }

    public Metered<AnswerOutcome> answer(String question, String model, String sessionId) {
        return meter.measure(sessionId, () -> answers.answer(question, model, sessionId));
    }

    public Metered<AnswerOutcome> decide(String id, List<Decision> chosen) {
        return meter.measure(decisions.sessionOf(id), () -> decisions.decide(id, chosen));
    }
}
