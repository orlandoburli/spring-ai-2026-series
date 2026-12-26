package br.com.orlandoburli.procurement.exception;

import java.time.Duration;

/** A client used up one of its limits. The message is written for that client. */
public abstract class RateLimitedException extends RuntimeException {

    private final Duration retryAfter;

    protected RateLimitedException(String message, Duration retryAfter) {
        super(message);
        this.retryAfter = retryAfter;
    }

    public Duration retryAfter() {
        return retryAfter;
    }

    /** The metric's kind tag. */
    public abstract String kind();
}
