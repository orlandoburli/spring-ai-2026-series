package br.com.orlandoburli.procurement.exception;

import java.time.Duration;

/** The client's hourly dollar allowance is spent. */
public class AllowanceExceededException extends RateLimitedException {

    public AllowanceExceededException(Duration retryAfter) {
        super("Your hourly allowance is spent. It returns in about "
                + Math.max(1, retryAfter.plusSeconds(59).toMinutes()) + " minute(s).", retryAfter);
    }

    @Override
    public String kind() {
        return "dollars";
    }
}
