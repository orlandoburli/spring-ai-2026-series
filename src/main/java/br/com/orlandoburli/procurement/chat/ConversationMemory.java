package br.com.orlandoburli.procurement.chat;

import java.util.List;

import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.session.advisor.SessionTurnAdvisor;

/**
 * The session advisors. {@code /chat} uses all of them, so the history is added to the
 * prompt and both sides of the turn are stored. {@code /answer} uses only {@link #turns()},
 * which creates and compacts the session but stores no message.
 */
record ConversationMemory(List<Advisor> all) {

    Advisor turns() {
        return all.stream().filter(SessionTurnAdvisor.class::isInstance).findFirst().orElseThrow();
    }
}
