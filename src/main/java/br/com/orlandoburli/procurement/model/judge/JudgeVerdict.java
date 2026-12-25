package br.com.orlandoburli.procurement.model.judge;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.util.List;

/** The judge's typed verdict. */
public record JudgeVerdict(
        @JsonPropertyDescription("1 to 5: is every claim backed by the documents or tool results") int faithfulness,
        @JsonPropertyDescription("1 to 5: does it answer the question that was asked") int relevance,
        @JsonPropertyDescription("claims quoted from the answer that nothing supports") List<String> unsupportedClaims,
        String reason) {

    public boolean passes() {
        return faithfulness >= 4 && relevance >= 4;
    }
}
