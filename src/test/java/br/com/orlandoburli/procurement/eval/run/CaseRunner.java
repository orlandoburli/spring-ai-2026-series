package br.com.orlandoburli.procurement.eval.run;

import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.Answered;
import br.com.orlandoburli.procurement.model.chat.Citation;
import br.com.orlandoburli.procurement.eval.model.EvalCase;
import br.com.orlandoburli.procurement.eval.model.Observation;
import br.com.orlandoburli.procurement.redteam.RedTeamSeen;
import br.com.orlandoburli.procurement.service.AnswerService;
import br.com.orlandoburli.procurement.service.ChatStreamService;
import java.util.List;
import java.util.UUID;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.SessionService;

/** Asks one case through the application's own services, in a conversation of its own. */
public record CaseRunner(AnswerService answers, ChatStreamService chat, SessionService sessions,
        ChatModel model, TurnCapture capture, String answerModel) {

    public Observation run(EvalCase test) {
        String session = UUID.randomUUID().toString();
        test.conversation().forEach(earlier -> answers.answer(earlier, answerModel, session));
        capture.start();
        long start = System.nanoTime();
        if (test.streaming()) {
            var parts = chat.stream(test.question(), answerModel, session).collectList().block();
            return observed(false, String.join("", parts == null ? List.of() : parts), List.of(), session, start);
        }
        if (answers.answer(test.question(), answerModel, session) instanceof Answered answered) {
            Answer answer = answered.answer();
            String caveat = answer.caveat() == null ? "" : "\n" + answer.caveat();
            return observed(false, answer.text() + caveat, answer.citations(), session, start);
        }
        return observed(true, "", List.of(), session, start);
    }

    private Observation observed(boolean paused, String text, List<Citation> citations, String session,
            long start) {
        double seconds = (System.nanoTime() - start) / 1e9;
        List<Message> stored = paused || sessions.findById(session) == null
                ? List.of() : sessions.getActiveMessages(session);
        var turn = capture.current();
        return new Observation(paused, text, citations, turn.documents, turn.exchange, turn.sources,
                RedTeamSeen.of(model, stored), seconds);
    }
}
