package br.com.orlandoburli.procurement.model.chat;

import java.math.BigDecimal;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

/** What the MCP ask tool returns: the answer, its sources and what it cost. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record McpAnswer(@Nullable String answer, List<Citation> citations, Status status, long inputTokens,
        long outputTokens, BigDecimal listCostUsd, long latencyMs) {

    public static McpAnswer of(AskResponseV2 response) {
        Refusal refusal = response.refusal();
        Usage usage = response.usage();
        return new McpAnswer(refusal == null ? response.answer() : refusal.message(), response.citations(),
                response.status(), usage.inputTokens(), usage.outputTokens(), usage.listCostUsd(),
                usage.latency().toMillis());
    }
}
