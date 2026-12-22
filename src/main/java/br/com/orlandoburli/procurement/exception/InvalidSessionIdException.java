package br.com.orlandoburli.procurement.exception;

public class InvalidSessionIdException extends RuntimeException {

    public InvalidSessionIdException() {
        super("X-Session-Id must have 1 to 128 letters, digits, dots, hyphens or underscores");
    }
}
