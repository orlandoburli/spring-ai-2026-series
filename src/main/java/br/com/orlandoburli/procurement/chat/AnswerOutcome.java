package br.com.orlandoburli.procurement.chat;

import java.util.List;
import java.util.Map;

/** What a question gets: an answer, or the calls that wait for a decision. */
sealed interface AnswerOutcome {

    record Answered(String sessionId, Answer answer) implements AnswerOutcome {
    }

    record Paused(String sessionId, Pending pending) implements AnswerOutcome {
    }

    /** The body of the 202 response. */
    record Pending(String pendente, List<Call> chamadas) {
    }

    record Call(String chave, String ferramenta, Map<String, Object> argumentos) {
    }
}
