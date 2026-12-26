package br.com.orlandoburli.procurement.exception;

import java.time.Duration;

/** The client asked for more lookups than a minute allows. */
public class LookupLimitException extends RateLimitedException {

    public LookupLimitException(long perMinute, Duration retryAfter) {
        super("Too many lookups: " + perMinute + " a minute. Try again in "
                + Math.max(1, retryAfter.toSeconds()) + " second(s).", retryAfter);
    }

    @Override
    public String kind() {
        return "requests";
    }
}
