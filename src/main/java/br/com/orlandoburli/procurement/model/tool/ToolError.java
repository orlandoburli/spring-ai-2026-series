package br.com.orlandoburli.procurement.model.tool;

/** Arguments the tool does not accept. The model reads the message and can try again. */
public record ToolError(String error) implements ToolResult {
}
