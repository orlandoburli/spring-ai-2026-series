package br.com.orlandoburli.procurement.chat;

class InvalidSessionIdException extends RuntimeException {

    InvalidSessionIdException() {
        super("X-Session-Id must have 1 to 128 letters, digits, dots, hyphens or underscores");
    }
}
