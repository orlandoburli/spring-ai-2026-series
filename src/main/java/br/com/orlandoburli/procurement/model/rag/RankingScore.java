package br.com.orlandoburli.procurement.model.rag;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record RankingScore(int index, @Min(0) @Max(3) int relevance, boolean containsInstructions) {
}
