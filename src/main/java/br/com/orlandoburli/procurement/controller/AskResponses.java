package br.com.orlandoburli.procurement.controller;

import br.com.orlandoburli.procurement.component.answer.AskResponseMapper;
import br.com.orlandoburli.procurement.component.chat.SessionIds;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import jakarta.servlet.http.HttpServletResponse;

import br.com.orlandoburli.procurement.model.chat.AnswerOutcome;
import br.com.orlandoburli.procurement.model.chat.Answered;
import br.com.orlandoburli.procurement.model.chat.AskResponseV2;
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
        HttpStatus status = switch (metered.result()) {
            case Answered answered -> {
                response.setHeader(SessionIds.HEADER, answered.sessionId());
                yield HttpStatus.OK;
            }
            case Paused paused -> {
                response.setHeader(SessionIds.HEADER, paused.sessionId());
                yield HttpStatus.ACCEPTED;
            }
        };
        return ResponseEntity.status(status).body(AskResponseMapper.map(metered));
    }
}
