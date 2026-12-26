package br.com.orlandoburli.procurement.component.ratelimit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.distributed.BucketProxy;
import io.github.bucket4j.distributed.proxy.ProxyManager;

import br.com.orlandoburli.procurement.config.RateLimitProperties;
import br.com.orlandoburli.procurement.exception.AllowanceExceededException;

/**
 * Each client's dollars for the hour, one token per millionth. A question's price is known
 * only after its calls, so it is paid after: the balance may go below zero, and the next
 * question waits for the refill.
 */
@Component
@Profile("!worker")
public class Allowance {

    private static final int MICROS = 6;

    private final ProxyManager<String> buckets;
    private final RateLimitProperties limits;

    public Allowance(ProxyManager<String> buckets, RateLimitProperties limits) {
        this.buckets = buckets;
        this.limits = limits;
    }

    /** Called before the first model call of a question. */
    public void require(String clientId) {
        BucketProxy bucket = bucket(clientId);
        if (bucket.getAvailableTokens() <= 0) {
            long nanos = bucket.estimateAbilityToConsume(1).getNanosToWaitForRefill();
            throw new AllowanceExceededException(Duration.ofNanos(nanos));
        }
    }

    public void charge(String clientId, BigDecimal usd) {
        long micros = micros(usd);
        if (micros > 0) {
            bucket(clientId).consumeIgnoringRateLimits(micros);
        }
    }

    public BigDecimal remainingUsd(String clientId) {
        return BigDecimal.valueOf(bucket(clientId).getAvailableTokens(), MICROS);
    }

    private BucketProxy bucket(String clientId) {
        long capacity = micros(limits.allowanceFor(clientId));
        // The capacity is part of the key, so a changed allowance starts a new bucket.
        return buckets.builder().build("usd:" + clientId + ":" + capacity, () -> BucketConfiguration.builder()
            .addLimit(Bandwidth.builder().capacity(capacity).refillGreedy(capacity, limits.window()).build())
            .build());
    }

    private static long micros(BigDecimal usd) {
        return usd.movePointRight(MICROS).setScale(0, RoundingMode.CEILING).longValueExact();
    }
}
