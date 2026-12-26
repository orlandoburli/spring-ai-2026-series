package br.com.orlandoburli.procurement.config;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * What one client may use. The dollar allowance is at list price and refills over the
 * window; {@code clients} overrides it by client id.
 */
@ConfigurationProperties("procurement.rate-limit")
public record RateLimitProperties(@DefaultValue("0.50") BigDecimal hourlyUsd, @DefaultValue("1h") Duration window,
        @DefaultValue Map<String, BigDecimal> clients, @DefaultValue("60") long lookupsPerMinute) {

    public BigDecimal allowanceFor(String clientId) {
        return clients.getOrDefault(clientId, hourlyUsd);
    }
}
