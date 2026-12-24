package br.com.orlandoburli.procurement.component.guard;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;

import br.com.orlandoburli.procurement.model.guard.TokenMap;

/**
 * A tool as the model sees it: the arguments get their real values back just before the
 * call, and the result is screened and tokenized on the way to the model.
 */
public record TokenizingToolCallback(ToolCallback delegate, TextFilter resultFilter) implements ToolCallback {

    private static final String FORGOTTEN =
            "{\"error\":\"that CPF is no longer available: ask the user to type it again\"}";

    @Override
    public ToolDefinition getToolDefinition() {
        return delegate.getToolDefinition();
    }

    /** Carries requiresConfirmation, so the pause of the refresh tool still works. */
    @Override
    public ToolMetadata getToolMetadata() {
        return delegate.getToolMetadata();
    }

    @Override
    public String call(String input) {
        return call(input, null);
    }

    @Override
    public String call(String input, @Nullable ToolContext context) {
        TokenMap tokens = context != null && context.getContext().get(TokenMap.KEY) instanceof TokenMap map
                ? map : new TokenMap();
        String real = tokens.restore(input);
        if (PersonalDataRedactor.hasCpfToken(real)) {
            return FORGOTTEN;
        }
        return JsonTextFields.rewrite(delegate.call(real), text -> resultFilter.apply(text, tokens));
    }
}
