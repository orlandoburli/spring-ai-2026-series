package br.com.orlandoburli.procurement.dao;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import tools.jackson.databind.json.JsonMapper;

import br.com.orlandoburli.procurement.model.chat.RetrievedSources;
import br.com.orlandoburli.procurement.model.chat.PendingCalls;

@Testcontainers(disabledWithoutDocker = true)
class PendingToolCallsTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    private static final Instant NOW = Instant.parse("2026-12-14T12:00:00Z");

    private static final AssistantMessage REPLY = AssistantMessage.builder()
        .content("")
        .toolCalls(List.of(new AssistantMessage.ToolCall("call-1", "function", "refreshAgencyData", "{}")))
        .build();

    private static final PendingCalls PENDING = new PendingCalls("s1", "Download", "m",
            List.of(new SystemMessage("rules"), new UserMessage("Download"), REPLY,
                    ToolResponseMessage.builder()
                        .responses(List.of(new ToolResponseMessage.ToolResponse("call-1", "x", "{}")))
                        .build()),
            REPLY, Set.of("call-1"),
            new RetrievedSources(Set.of("c-1"), Map.of("14.133/2021", Set.of("75")), Set.of()));

    @Test
    void readsBackThePausedConversationOnce() {
        PendingToolCalls table = table(NOW);

        String id = table.save(PENDING);
        PendingCalls found = table.find(id).orElseThrow();

        assertThat(found.prompt()).extracting(Message::getMessageType)
            .containsExactlyElementsOf(PENDING.prompt().stream().map(Message::getMessageType).toList());
        assertThat(found.reply().getToolCalls()).isEqualTo(REPLY.getToolCalls());
        assertThat(found.awaiting()).containsExactly("call-1");
        assertThat(found.sources()).isEqualTo(PENDING.sources());
        assertThat(table.remove(id)).isTrue();
        assertThat(table.remove(id)).isFalse();
    }

    @Test
    void dropsItAfterFifteenMinutes() {
        String id = table(NOW).save(PENDING);

        assertThat(table(NOW.plus(JdbcPendingToolCalls.TIME_TO_LIVE).minusSeconds(1)).find(id)).isPresent();
        assertThat(table(NOW.plus(JdbcPendingToolCalls.TIME_TO_LIVE)).find(id)).isEmpty();
    }

    private static PendingToolCalls table(Instant now) {
        var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword());
        return new JdbcPendingToolCalls(JdbcClient.create(dataSource), JsonMapper.shared(),
                Clock.fixed(now, ZoneOffset.UTC));
    }
}
