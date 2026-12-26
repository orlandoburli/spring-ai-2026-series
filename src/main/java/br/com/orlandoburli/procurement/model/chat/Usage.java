package br.com.orlandoburli.procurement.model.chat;

import java.math.BigDecimal;
import java.time.Duration;

import br.com.orlandoburli.procurement.model.cost.QuestionUsage;

/** Tokens, cost and time of one question. */
public record Usage(long inputTokens, long outputTokens, BigDecimal costUsd, BigDecimal listCostUsd,
        Duration latency) {

    public static Usage of(QuestionUsage usage) {
        return new Usage(usage.inputTokens(), usage.outputTokens(), usage.costUsd(), usage.listCostUsd(),
                usage.latency());
    }
}
