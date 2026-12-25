package br.com.orlandoburli.procurement.controller;

import br.com.orlandoburli.procurement.component.chat.SessionIds;
import java.util.List;

import org.springframework.http.ResponseEntity;

import jakarta.servlet.http.HttpServletResponse;

import br.com.orlandoburli.procurement.component.guard.FixedAnswers;
import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.AnswerOutcome;
import br.com.orlandoburli.procurement.model.chat.Answered;
import br.com.orlandoburli.procurement.model.chat.Paused;
import br.com.orlandoburli.procurement.model.cost.Metered;

/** The two response shapes of one outcome. */
final class AskResponses {

    private AskResponses() {
    }

    /** Version 1, frozen: the answer itself, or the paused calls with a 202. */
    static ResponseEntity<Object> v1(AnswerOutcome outcome, HttpServletResponse response) {
        return switch (outcome) {
            case Answered answered -> {
                response.setHeader(SessionIds.HEADER, answered.sessionId());
                yield ResponseEntity.ok(answered.answer());
            }
            case Paused paused -> {
                response.setHeader(SessionIds.HEADER, paused.sessionId());
                yield ResponseEntity.accepted().body(paused.pending());
            }
        };
    }

    static ResponseEntity<AskResponseV2> v2(Metered<AnswerOutcome> metered, HttpServletResponse response) {
        Usage usage = Usage.of(metered.usage());
        return switch (metered.result()) {
            case Answered answered -> {
                response.setHeader(SessionIds.HEADER, answered.sessionId());
                yield ResponseEntity.ok(answered(answered.answer(), metered.degraded(), usage));
            }
            case Paused paused -> {
                response.setHeader(SessionIds.HEADER, paused.sessionId());
                yield ResponseEntity.accepted()
                    .body(new AskResponseV2(null, List.of(), null, null, Status.NEEDS_CONFIRMATION,
                            paused.pending(), null, usage));
            }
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
