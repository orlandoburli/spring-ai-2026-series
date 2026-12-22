package br.com.orlandoburli.procurement.exception;

import java.util.Set;

/** The request named a model that is not in {@code assistant.models.allowed}. */
public class UnknownModelException extends RuntimeException {

    public UnknownModelException(String requested, Set<String> allowed) {
        super("Unknown model '" + requested + "'. Allowed: " + String.join(", ", allowed));
    }
}
