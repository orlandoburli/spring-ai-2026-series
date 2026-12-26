package br.com.orlandoburli.watcher.exception;

/** The task cannot be done. The message goes back to the A2A caller. */
public class ReviewException extends RuntimeException {

    public ReviewException(String message) {
        super(message);
    }
}
