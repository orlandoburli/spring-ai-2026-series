package br.com.orlandoburli.procurement.component.answer;

import java.util.List;

import br.com.orlandoburli.procurement.component.guard.FixedAnswers;
import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.AnswerOutcome;
import br.com.orlandoburli.procurement.model.chat.Answered;
import br.com.orlandoburli.procurement.model.chat.AskResponseV2;
import br.com.orlandoburli.procurement.model.chat.Paused;
import br.com.orlandoburli.procurement.model.chat.Refusal;
import br.com.orlandoburli.procurement.model.chat.Status;
import br.com.orlandoburli.procurement.model.chat.Usage;
import br.com.orlandoburli.procurement.model.cost.Metered;

/** The one shape of every outcome, for API version 2 and the MCP ask tool. */
public final class AskResponseMapper {

    private AskResponseMapper() {
    }

    public static AskResponseV2 map(Metered<AnswerOutcome> metered) {
        Usage usage = Usage.of(metered.usage());
        return switch (metered.result()) {
            case Answered answered -> answered(answered.answer(), metered.degraded(), usage);
            case Paused paused -> new AskResponseV2(null, List.of(), null, null, Status.NEEDS_CONFIRMATION,
                    paused.pending(), null, usage);
        };
    }

    private static AskResponseV2 answered(Answer answer, boolean degraded, Usage usage) {
        if (FixedAnswers.isRefusal(answer)) {
            return new AskResponseV2(null, List.of(), null, null, Status.REFUSED, null,
                    new Refusal("OUT_OF_SCOPE", answer.text()), usage);
        }
        return new AskResponseV2(answer.text(), answer.citations(), answer.confidence(), answer.caveat(),
                degraded ? Status.DEGRADED : Status.ANSWERED, null, null, usage);
    }
}
