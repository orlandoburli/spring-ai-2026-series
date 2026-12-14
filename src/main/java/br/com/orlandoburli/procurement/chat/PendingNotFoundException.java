package br.com.orlandoburli.procurement.chat;

class PendingNotFoundException extends RuntimeException {

    PendingNotFoundException() {
        super("No pending calls with this id: already decided, expired or never created");
    }
}
