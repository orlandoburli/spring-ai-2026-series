package br.com.orlandoburli.procurement.tool;

import org.jspecify.annotations.Nullable;

import br.com.orlandoburli.procurement.model.tool.ToolError;

/** The row limit of the listing tools. */
public final class ToolLimits {

    public static final int MAX_ROWS = 10;

    private ToolLimits() {
    }

    static @Nullable ToolError problem(int limit) {
        return limit < 1 || limit > MAX_ROWS ? new ToolError("limit goes from 1 to 10") : null;
    }
}
