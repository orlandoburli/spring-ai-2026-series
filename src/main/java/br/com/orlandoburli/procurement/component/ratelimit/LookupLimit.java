package br.com.orlandoburli.procurement.component.ratelimit;

import java.time.Duration;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.distributed.proxy.ProxyManager;

import br.com.orlandoburli.procurement.config.RateLimitProperties;
import br.com.orlandoburli.procurement.exception.LookupLimitException;

/** Lookups call no model, so they are limited by number, not by price. */
@Component
@Profile("!worker")
public class LookupLimit {

    private final ProxyManager<String> buckets;
    private final long perMinute;

    public LookupLimit(ProxyManager<String> buckets, RateLimitProperties limits) {
        this.buckets = buckets;
        this.perMinute = limits.lookupsPerMinute();
    }

    public void require(String clientId) {
        var probe = buckets.builder()
            .build("lookups:" + clientId + ":" + perMinute, () -> BucketConfiguration.builder()
                .addLimit(Bandwidth.builder()
                    .capacity(perMinute)
                    .refillGreedy(perMinute, Duration.ofMinutes(1))
                    .build())
                .build())
            .tryConsumeAndReturnRemaining(1);
        if (!probe.isConsumed()) {
            throw new LookupLimitException(perMinute, Duration.ofNanos(probe.getNanosToWaitForRefill()));
        }
    }
}
