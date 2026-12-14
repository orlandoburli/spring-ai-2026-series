package br.com.orlandoburli.procurement.chat;

import java.util.Set;

class InvalidDecisionsException extends RuntimeException {

    InvalidDecisionsException(Set<String> awaiting) {
        super("Send one decision for each of these calls, and no other: " + awaiting);
    }
}
