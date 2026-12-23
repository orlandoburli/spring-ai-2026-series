package br.com.orlandoburli.procurement.component.chat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class TodayAdvisorTests {

    @Test
    void addsTheDateToTheSystemMessage() {
        var advisor = new TodayAdvisor(Clock.fixed(Instant.parse("2026-12-23T12:00:00Z"), ZoneOffset.UTC));
        var request = ChatClientRequest.builder()
            .prompt(new Prompt(List.of(new SystemMessage("Rules."), new UserMessage("How many?"))))
            .build();

        var changed = advisor.before(request, mock()).prompt();

        assertThat(changed.getSystemMessage().getText()).isEqualTo("Rules.\nToday is 2026-12-23.");
        assertThat(changed.getUserMessage().getText()).isEqualTo("How many?");
    }
}
