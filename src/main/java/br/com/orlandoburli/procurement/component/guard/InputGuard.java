package br.com.orlandoburli.procurement.component.guard;

import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.guard.IncomingQuestion;
import br.com.orlandoburli.procurement.model.guard.ScreenedQuestion;
import br.com.orlandoburli.procurement.model.guard.TokenMap;

/**
 * The first thing a question meets: personal data goes behind tokens, then each
 * {@link QuestionGuard} has its say. A rejected question is not searched, sent to a tool or stored.
 */
@Component
@Profile("!worker")
public class InputGuard {

    private final Guardrails guardrails;

    public InputGuard(Guardrails guardrails) {
        this.guardrails = guardrails;
    }

    public ScreenedQuestion screen(String question, List<Message> history) {
        var tokens = new TokenMap();
        String redacted = guardrails.questionFilter().apply(question, tokens);
        var incoming = new IncomingQuestion(redacted, previousQuestion(history));
        @Nullable Answer refusal = guardrails.questionGuards()
            .stream()
            .map(guard -> guard.check(incoming))
            .flatMap(Optional::stream)
            .findFirst()
            .orElse(null);
        return new ScreenedQuestion(redacted, tokens, refusal);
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
