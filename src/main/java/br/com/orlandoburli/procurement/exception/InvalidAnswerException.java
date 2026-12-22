package br.com.orlandoburli.procurement.exception;

import java.util.List;

/** The model did not produce a valid answer, even after being told what was wrong. */
public class InvalidAnswerException extends RuntimeException {

    public InvalidAnswerException(List<String> problems) {
        super("The model did not return a valid answer: " + String.join("; ", problems));
    }
}
