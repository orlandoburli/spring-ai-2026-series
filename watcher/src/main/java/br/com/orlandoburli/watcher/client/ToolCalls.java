package br.com.orlandoburli.watcher.client;

import java.util.Map;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import tools.jackson.databind.json.JsonMapper;

import br.com.orlandoburli.watcher.exception.ReviewException;

/** Typed calls on one open MCP connection. */
public class ToolCalls implements AutoCloseable {

    private final McpSyncClient client;
    private final JsonMapper json;

    ToolCalls(McpSyncClient client, JsonMapper json) {
        this.client = client;
        this.json = json;
    }

    public <T> T call(String tool, Map<String, Object> arguments, Class<T> type) {
        var result = client.callTool(new CallToolRequest(tool, arguments));
        if (Boolean.TRUE.equals(result.isError())) {
            String reason = result.content().isEmpty() || !(result.content().getFirst() instanceof TextContent text)
                    ? "no reason given" : text.text();
            throw new ReviewException("The assistant refused " + tool + ": " + reason);
        }
        return json.convertValue(result.structuredContent(), type);
    }

    @Override
    public void close() {
        client.close();
    }
}
