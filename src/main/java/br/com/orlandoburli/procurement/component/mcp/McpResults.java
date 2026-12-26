package br.com.orlandoburli.procurement.component.mcp;

import java.util.function.Supplier;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.component.guard.JsonTextFields;
import br.com.orlandoburli.procurement.component.guard.PersonalDataRedactor;
import br.com.orlandoburli.procurement.component.ratelimit.LookupLimit;
import br.com.orlandoburli.procurement.component.ratelimit.Rejections;
import br.com.orlandoburli.procurement.component.security.CurrentClient;
import br.com.orlandoburli.procurement.exception.LookupLimitException;
import br.com.orlandoburli.procurement.exception.McpToolException;
import br.com.orlandoburli.procurement.model.guard.TokenMap;
import br.com.orlandoburli.procurement.model.tool.ToolError;
import br.com.orlandoburli.procurement.model.tool.ToolResult;
import tools.jackson.databind.json.JsonMapper;

/**
 * A lookup's result as it leaves the app: a refused argument becomes a tool error, and
 * CPFs are masked, since the client may hand the result to a model.
 */
@Component
@Profile("!worker & !ingest")
public class McpResults {

    private final JsonMapper json;

    private final LookupLimit limit;
    private final CurrentClient client;
    private final Rejections rejections;

    public McpResults(JsonMapper json, LookupLimit limit, CurrentClient client, Rejections rejections) {
        this.json = json;
        this.limit = limit;
        this.client = client;
        this.rejections = rejections;
    }

    public <T extends ToolResult> T of(Supplier<ToolResult> lookup, Class<T> type) {
        admit();
        ToolResult result = lookup.get();
        if (result instanceof ToolError error) {
            throw new McpToolException(error.error());
        }
        var tokens = new TokenMap();
        String masked = JsonTextFields.rewrite(json.writeValueAsString(result),
                text -> PersonalDataRedactor.mask(text, tokens));
        return json.readValue(masked, type);
    }

    private void admit() {
        try {
            limit.require(client.id());
        }
        catch (LookupLimitException e) {
            rejections.count(e, "mcp");
            throw e;
        }
    }
}
