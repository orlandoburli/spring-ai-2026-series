package br.com.orlandoburli.procurement.model.chat;

import java.util.List;

import org.jspecify.annotations.Nullable;


/** Version 2: one shape for every outcome. */
public record AskResponseV2(@Nullable String answer, List<Citation> citations, @Nullable Confidence confidence,
        @Nullable String caveat, Status status, @Nullable PendingDecision pending, @Nullable Refusal refusal,
        Usage usage) {
}
