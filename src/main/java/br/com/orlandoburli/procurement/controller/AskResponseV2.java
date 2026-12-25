package br.com.orlandoburli.procurement.controller;

import java.util.List;

import org.jspecify.annotations.Nullable;

import br.com.orlandoburli.procurement.model.chat.Citation;
import br.com.orlandoburli.procurement.model.chat.Confidence;
import br.com.orlandoburli.procurement.model.chat.PendingDecision;

/** Version 2: one shape for every outcome. */
public record AskResponseV2(@Nullable String answer, List<Citation> citations, @Nullable Confidence confidence,
        @Nullable String caveat, Status status, @Nullable PendingDecision pending, @Nullable Refusal refusal,
        Usage usage) {
}
