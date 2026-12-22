package br.com.orlandoburli.procurement.exception;

public class PendingNotFoundException extends RuntimeException {

    public PendingNotFoundException() {
        super("No pending calls with this id: already decided, expired or never created");
    }
}
