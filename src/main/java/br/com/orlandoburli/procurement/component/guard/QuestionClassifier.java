package br.com.orlandoburli.procurement.component.guard;

import org.jspecify.annotations.Nullable;

import br.com.orlandoburli.procurement.model.guard.InputVerdict;

/** Decides whether a question is one this assistant should work on. */
@FunctionalInterface
public interface QuestionClassifier {

    /** @param previous the question before this one, in a conversation */
    InputVerdict classify(String question, @Nullable String previous);
}
