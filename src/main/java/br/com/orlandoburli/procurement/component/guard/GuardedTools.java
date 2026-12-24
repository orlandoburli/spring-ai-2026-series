package br.com.orlandoburli.procurement.component.guard;

import java.util.Arrays;

import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Every tool the model can call goes through {@link TokenizingToolCallback}. */
@Component
@Profile("!worker")
public class GuardedTools {

    private final TextFilter resultFilter;

    public GuardedTools(Guardrails guardrails) {
        this.resultFilter = guardrails.toolResultFilter();
    }

    public ToolCallback[] wrap(Object... tools) {
        return Arrays.stream(ToolCallbacks.from(tools))
            .map(tool -> new TokenizingToolCallback(tool, resultFilter))
            .toArray(ToolCallback[]::new);
    }
}
