package br.com.orlandoburli.procurement.chat;

class ToolLimitException extends RuntimeException {

    ToolLimitException() {
        super("The model asked for more tool calls than one question allows");
    }
}
