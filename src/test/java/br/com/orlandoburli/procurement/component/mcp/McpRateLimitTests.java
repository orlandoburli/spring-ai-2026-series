package br.com.orlandoburli.procurement.component.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.TextContent;

import br.com.orlandoburli.procurement.component.ratelimit.Allowance;

/** A refusal reaches an MCP client as a tool error it can read. */
@TestPropertySource(properties = "procurement.rate-limit.lookups-per-minute=1")
class McpRateLimitTests extends McpServerFixture {

    @Autowired
    Allowance allowance;

    @Test
    void theSecondLookupOfAMinuteIsAToolError() {
        var request = new CallToolRequest("find-agencies", Map.of("name", "CUIABA"));
        try (var client = client(READ_TOKEN)) {
            client.callTool(request);
            var refused = client.callTool(request);

            assertThat(refused.isError()).isTrue();
            assertThat(((TextContent) refused.content().getFirst()).text()).contains("Too many lookups");
        }
    }

    @Test
    void aSpentAllowanceRefusesAsk() {
        scopes("procurement.read procurement.ask");
        allowance.charge("tests", BigDecimal.ONE);
        var request = new CallToolRequest("ask", Map.of("question", "What is a bid?"));
        try (var client = client(READ_TOKEN)) {
            var refused = client.callTool(request);

            assertThat(refused.isError()).isTrue();
            assertThat(((TextContent) refused.content().getFirst()).text()).contains("hourly allowance is spent");
        }
    }
}
