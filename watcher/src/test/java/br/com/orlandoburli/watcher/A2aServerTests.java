package br.com.orlandoburli.watcher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.a2aproject.sdk.client.transport.spi.interceptors.ClientCallContext;
import org.a2aproject.sdk.client.http.A2ACardResolver;
import org.a2aproject.sdk.spec.AgentCard;
import org.a2aproject.sdk.spec.Artifact;
import org.a2aproject.sdk.spec.DataPart;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.a2a.client.A2ARemoteAgent;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.com.orlandoburli.watcher.client.AssistantClient;
import br.com.orlandoburli.watcher.client.AssistantTools;
import br.com.orlandoburli.watcher.model.assistant.Agency;

/** A real A2A client against the running agent; the assistant and the model are stubs. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
        properties = { "server.port=18090", "watcher.public-url=http://localhost:18090" })
@Testcontainers(disabledWithoutDocker = true)
class A2aServerTests {

    private static final String URL = "http://localhost:18090";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @MockitoBean
    AssistantClient assistant;

    @MockitoBean
    AssistantTools tools;

    @MockitoBean
    ChatModel model;

    @MockitoBean
    JwtDecoder decoder;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void stubs() {
        when(tools.agency(any(), anyString())).thenReturn(new Agency("03533064000146", "MUNICIPIO DE CUIABA", 10));
        when(tools.activity(any(), anyString(), any(), any())).thenReturn(Activity.withOneLargeContract());
        when(model.call(any(Prompt.class)))
            .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("Contract big stands out.")))));
        when(decoder.decode(anyString())).thenReturn(Jwt.withTokenValue("t")
            .header("alg", "none")
            .claim("scope", "watcher.review")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60))
            .build());
    }

    @Test
    void theCardIsPublicAndDeclaresOAuth() throws Exception {
        AgentCard card = card();

        assertThat(card.skills()).singleElement().satisfies(skill -> assertThat(skill.id()).isEqualTo("review-contracts"));
        assertThat(card.securitySchemes()).containsKey("oauth");
    }

    @Test
    void aTaskNeedsAToken() throws Exception {
        try (var http = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(URI.create(URL + "/"))
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .header("Content-Type", "application/json")
                .build();

            assertThat(http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(401);
        }
    }

    @Test
    void theReportComesBackWithFindingsAndCost() throws Exception {
        List<Artifact> artifacts = watcher("t")
            .result(Map.of("agency", "Cuiaba", "from", "2026-11-01", "to", "2026-11-30"))
            .output();

        assertThat(artifacts).singleElement().satisfies(artifact -> {
            assertThat(artifact.metadata()).containsKeys("model_calls", "cost_usd", "list_cost_usd");
            var report = (Map<?, ?>) ((DataPart) artifact.parts().getFirst()).data();
            assertThat(report.get("cnpj")).isEqualTo("03533064000146");
            assertThat(report.get("from")).isEqualTo(LocalDate.of(2026, 11, 1).toString());
            assertThat((List<?>) report.get("findings")).hasSize(2);
        });
        assertThat(jdbc.sql("SELECT count(*) FROM watcher.flag").query(Long.class).single()).isEqualTo(2);
    }

    @Test
    void aWrongTokenIsRefused() {
        when(decoder.decode(anyString())).thenThrow(new org.springframework.security.oauth2.jwt.BadJwtException("no"));

        assertThatThrownBy(() -> watcher("x").result(Map.of("agency", "Cuiaba")).output())
            .isInstanceOf(RuntimeException.class);
    }

    private static AgentCard card() throws Exception {
        return A2ACardResolver.builder().baseUrl(URL).build().getAgentCard();
    }

    private static Agent<Map<String, String>, List<Artifact>> watcher(String token) throws Exception {
        return A2ARemoteAgent.builder(card())
            .inputType(new ParameterizedTypeReference<Map<String, String>>() {
            })
            .outputConverter(new ParameterizedTypeReference<List<Artifact>>() {
            }, (artifacts, context) -> artifacts)
            .callContext(context -> new ClientCallContext(Map.of(), Map.of("Authorization", "Bearer " + token)))
            .build();
    }
}
