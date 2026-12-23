package br.com.orlandoburli.procurement.component.guard;

import java.util.Arrays;

import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;

/** Every tool the model can call goes through {@link TokenizingToolCallback}. */
public final class GuardedTools {

    private GuardedTools() {
    }

    public static ToolCallback[] wrap(Object... tools) {
        return Arrays.stream(ToolCallbacks.from(tools))
            .map(TokenizingToolCallback::new)
            .toArray(ToolCallback[]::new);
    }
}
