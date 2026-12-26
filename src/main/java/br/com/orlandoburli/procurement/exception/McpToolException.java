package br.com.orlandoburli.procurement.exception;

/** An MCP call that is refused. The message reaches the client as a tool error. */
public class McpToolException extends RuntimeException {

    public McpToolException(String message) {
        super(message);
    }
}
