package br.com.orlandoburli.procurement.chat;

import java.util.Set;

/** The request named a model that is not in {@code assistant.models.allowed}. */
class UnknownModelException extends RuntimeException {

    UnknownModelException(String requested, Set<String> allowed) {
        super("Unknown model '" + requested + "'. Allowed: " + String.join(", ", allowed));
    }
}
