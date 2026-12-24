package br.com.orlandoburli.procurement.exception;

import java.util.List;

/** The model did not produce a valid answer, even after being told what was wrong. */
public class InvalidAnswerException extends RuntimeException {

    /** The problem of a reply that could not be read at all, as opposed to one that broke a rule. */
    public static final String UNREADABLE = "the reply was not JSON matching the schema";

    public InvalidAnswerException(List<String> problems) {
        super("The model did not return a valid answer: " + String.join("; ", problems));
    }
}
