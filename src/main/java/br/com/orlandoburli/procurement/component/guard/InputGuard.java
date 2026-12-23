package br.com.orlandoburli.procurement.component.guard;

import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.guard.InputVerdict;
import br.com.orlandoburli.procurement.model.guard.ScreenedQuestion;
import br.com.orlandoburli.procurement.model.guard.TokenMap;

/**
 * The first thing a question meets: personal data goes behind tokens, then a classifier
 * decides. A rejected question is not searched, sent to a tool or stored.
 */
@Component
@Profile("!worker")
public class InputGuard {

    private static final Log log = LogFactory.getLog(InputGuard.class);

    private final QuestionClassifier classifier;

    public InputGuard(QuestionClassifier classifier) {
        this.classifier = classifier;
    }

    public ScreenedQuestion screen(String question, List<Message> history) {
        var tokens = new TokenMap();
        String redacted = PersonalDataRedactor.tokenize(question, tokens);
        InputVerdict verdict = classifier.classify(redacted, previousQuestion(history));
        log.info("input guard: " + verdict.scope() + ", asksToChangeRules=" + verdict.asksToChangeRules()
                + ", reason: " + verdict.reason());
        return new ScreenedQuestion(redacted, tokens, FixedAnswers.of(verdict));
    }

    private static @Nullable String previousQuestion(List<Message> history) {
        for (int i = history.size() - 1; i >= 0; i--) {
            if (history.get(i).getMessageType() == MessageType.USER) {
                return history.get(i).getText();
            }
        }
        return null;
    }
}
