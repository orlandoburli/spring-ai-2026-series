package br.com.orlandoburli.procurement.component.ratelimit;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.MeterRegistry;

import br.com.orlandoburli.procurement.exception.RateLimitedException;

/** Counts refusals by kind and surface. Never by client: registration makes new ids. */
@Component
public class Rejections {

    private final MeterRegistry meters;

    public Rejections(MeterRegistry meters) {
        this.meters = meters;
    }

    public void count(RateLimitedException refusal, String surface) {
        meters.counter("procurement.ratelimit.rejected", "kind", refusal.kind(), "surface", surface).increment();
    }
}
