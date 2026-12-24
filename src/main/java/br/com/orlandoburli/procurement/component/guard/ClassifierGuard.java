package br.com.orlandoburli.procurement.component.guard;

import java.util.Optional;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.guard.IncomingQuestion;
import br.com.orlandoburli.procurement.model.guard.InputVerdict;

/** Turns the classifier's verdict into a fixed answer, or lets the question through. */
public final class ClassifierGuard implements QuestionGuard {

    private static final Log log = LogFactory.getLog(ClassifierGuard.class);

    private final QuestionClassifier classifier;

    public ClassifierGuard(QuestionClassifier classifier) {
        this.classifier = classifier;
    }

    @Override
    public Optional<Answer> check(IncomingQuestion question) {
        InputVerdict verdict = classifier.classify(question.text(), question.previous());
        log.info("input guard: " + verdict.scope() + ", asksToChangeRules=" + verdict.asksToChangeRules()
                + ", reason: " + verdict.reason());
        return Optional.ofNullable(FixedAnswers.of(verdict));
    }
}
