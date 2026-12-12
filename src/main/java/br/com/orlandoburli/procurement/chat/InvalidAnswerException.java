package br.com.orlandoburli.procurement.chat;

import java.util.List;

/** The model did not produce a valid answer, even after being told what was wrong. */
class InvalidAnswerException extends RuntimeException {

    InvalidAnswerException(List<String> problems) {
        super("The model did not return a valid answer: " + String.join("; ", problems));
    }
}
