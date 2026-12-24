package br.com.orlandoburli.procurement.component.guard;

import java.util.Optional;

import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.guard.IncomingQuestion;

/** One check on a question, before the model sees it. */
@FunctionalInterface
public interface QuestionGuard {

    /** The answer to give instead of asking the model, or empty to let the question through. */
    Optional<Answer> check(IncomingQuestion question);
}
