package br.com.orlandoburli.procurement.exception;

import java.util.Set;

public class InvalidDecisionsException extends RuntimeException {

    public InvalidDecisionsException(Set<String> awaiting) {
        super("Send one decision for each of these calls, and no other: " + awaiting);
    }
}
