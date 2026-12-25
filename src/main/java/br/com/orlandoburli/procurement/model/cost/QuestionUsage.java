package br.com.orlandoburli.procurement.model.cost;

import java.math.BigDecimal;
import java.time.Duration;

/** Everything one question used. */
public record QuestionUsage(long inputTokens, long outputTokens, BigDecimal costUsd, BigDecimal listCostUsd,
        Duration latency) {
}
