package br.com.orlandoburli.procurement.component.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;

import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;

/** The MCP surface over HTTP, with real tokens checks and a real database. */
class McpServerTests extends McpServerFixture {

    private static final Map<String, Object> PERIOD = Map.of("agencyCnpj", "03533064000146",
            "from", "2026-11-01", "to", "2026-11-30");

    @Test
    void listsSevenReadOnlyToolsWithOutputSchemas() {
        try (var client = client(READ_TOKEN)) {
            var tools = client.listTools().tools();

            assertThat(tools).extracting(tool -> tool.name()).containsExactlyInAnyOrder("find-agencies",
                    "agency-totals", "largest-contracts", "top-suppliers", "compare-suppliers",
                    "contracts-by-category", "ask");
            assertThat(tools).allSatisfy(tool -> {
                assertThat(tool.annotations().readOnlyHint()).isTrue();
                assertThat(tool.outputSchema()).isNotEmpty();
            });
        }
    }

    @Test
    void everyLookupAnswersFromTheDatabase() {
        var calls = Map.of("find-agencies", Map.<String, Object>of("name", "Cuiaba"), "agency-totals", PERIOD,
                "largest-contracts", PERIOD, "top-suppliers", PERIOD, "contracts-by-category", PERIOD,
                "compare-suppliers", Map.<String, Object>of("taxIdA", "11", "taxIdB", "22",
                        "from", "2026-11-01", "to", "2026-11-30"));
        try (var client = client(READ_TOKEN)) {
            calls.forEach((name, arguments) -> {
                var result = client.callTool(new CallToolRequest(name, arguments));
                assertThat(result.isError()).as(name + " " + result.content()).isNotEqualTo(Boolean.TRUE);
                assertThat(result.structuredContent()).as(name).isNotNull();
            });
        }
    }

    @Test
    void aRefusedArgumentIsAToolError() {
        try (var client = client(READ_TOKEN)) {
            var result = client.callTool(new CallToolRequest("agency-totals",
                    Map.of("agencyCnpj", "03533064000146", "from", "2026-11-30", "to", "2026-11-01")));

            assertThat(result.isError()).isTrue();
            assertThat(result.content().toString()).contains("ends before it starts");
        }
    }

    @Test
    void aReadTokenCannotAsk() {
        try (var client = client(READ_TOKEN)) {
            var result = client.callTool(new CallToolRequest("ask", Map.of("question", "What is art. 75?")));

            assertThat(result.isError()).isTrue();
            assertThat(result.content().toString()).containsIgnoringCase("denied");
        }
    }

    @Test
    void noTokenIsRejected() {
        assertThatThrownBy(() -> client(null).listTools()).isInstanceOf(RuntimeException.class);
    }
}
