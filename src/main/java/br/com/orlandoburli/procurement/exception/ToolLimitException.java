package br.com.orlandoburli.procurement.exception;

public class ToolLimitException extends RuntimeException {

    public ToolLimitException() {
        super("The model asked for more tool calls than one question allows");
    }
}
