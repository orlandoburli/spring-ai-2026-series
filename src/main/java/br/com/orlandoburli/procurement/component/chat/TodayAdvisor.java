package br.com.orlandoburli.procurement.component.chat;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.core.Ordered;

/**
 * Adds today's date to the system message of each question. Without it the model guesses the
 * year of "in November", and a date written at startup goes stale.
 */
public record TodayAdvisor(Clock clock) implements BaseAdvisor {

    @Override
    public ChatClientRequest before(ChatClientRequest request, AdvisorChain chain) {
        String today = "\nToday is " + LocalDate.now(clock) + ".";
        return request.mutate()
            .prompt(request.prompt()
                .augmentSystemMessage(system -> system.mutate().text(system.getText() + today).build()))
            .build();
    }

    @Override
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain chain) {
        return response;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }
}
