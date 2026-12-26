package br.com.orlandoburli.watcher.client;

import java.util.Map;

import org.springframework.stereotype.Component;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import io.modelcontextprotocol.common.McpTransportContext;
import tools.jackson.databind.json.JsonMapper;

import br.com.orlandoburli.watcher.component.tracing.TraceHeaders;
import br.com.orlandoburli.watcher.config.WatcherProperties;

/**
 * The only way the watcher reaches contract data: the assistant's MCP server, with the
 * watcher's own token. One connection per task, so a restarted assistant costs nothing.
 */
@Component
public class AssistantClient {

    private final WatcherProperties properties;
    private final McpSyncHttpClientRequestCustomizer token;
    private final JsonMapper json;

    private final TraceHeaders trace;

    public AssistantClient(WatcherProperties properties, McpSyncHttpClientRequestCustomizer token, JsonMapper json,
            TraceHeaders trace) {
        this.properties = properties;
        this.token = token;
        this.json = json;
        this.trace = trace;
    }

    public ToolCalls open() {
        var transport = HttpClientStreamableHttpTransport.builder(properties.assistantUrl())
            .httpRequestCustomizer((request, method, uri, body, context) -> {
                token.customize(request, method, uri, body, context);
                if (context.get("traceparent") instanceof String parent) {
                    request.header("traceparent", parent);
                }
            })
            .build();
        var client = McpClient.sync(transport)
            .transportContextProvider(() -> McpTransportContext.create(Map.copyOf(trace.current())))
            .build();
        client.initialize();
        return new ToolCalls(client, json);
    }
}
