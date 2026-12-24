package br.com.orlandoburli.procurement.component.guard;

import java.util.List;

import br.com.orlandoburli.procurement.model.chat.Answer;

/** One check on an answer, before it leaves the app. */
@FunctionalInterface
public interface AnswerGuard {

    /** What is wrong with the answer, for the retry loop; empty when nothing is. */
    List<String> problems(Answer answer);
}
