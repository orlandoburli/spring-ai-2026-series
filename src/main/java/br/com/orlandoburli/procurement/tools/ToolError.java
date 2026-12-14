package br.com.orlandoburli.procurement.tools;

/** Arguments the tool does not accept. The model reads the message and can try again. */
record ToolError(String erro) implements ToolResult {
}
