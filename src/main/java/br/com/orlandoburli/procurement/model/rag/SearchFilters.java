package br.com.orlandoburli.procurement.model.rag;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder.Op;

/**
 * The conditions a question states; most questions state none. In the JSON schema every field
 * is required and accepts null: left optional, the model invented states and values for them.
 */
public record SearchFilters(
        @Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Nullable String state,
        @Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Nullable BigDecimal minValue,
        @Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Nullable BigDecimal maxValue,
        @Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Nullable LocalDate signedFrom,
        @Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Nullable LocalDate signedTo,
        @Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Nullable String norm) {

    private static final Set<String> STATES = Set.of("AC", "AL", "AM", "AP", "BA", "CE", "DF", "ES", "GO",
            "MA", "MG", "MS", "MT", "PA", "PB", "PE", "PI", "PR", "RJ", "RN", "RO", "RR", "RS", "SC", "SE",
            "SP", "TO");

    /** Drops what cannot be right, so a bad field makes the search wider, never narrower. */
    public SearchFilters validated(Set<String> norms) {
        String code = state == null ? null : state.strip().toUpperCase(Locale.ROOT);
        BigDecimal min = minValue != null && minValue.signum() > 0 ? minValue : null;
        BigDecimal max = maxValue != null && maxValue.signum() > 0 ? maxValue : null;
        if (min != null && max != null && min.compareTo(max) > 0) {
            min = null;
            max = null;
        }
        LocalDate from = signedFrom;
        LocalDate to = signedTo;
        if (from != null && to != null && from.isAfter(to)) {
            from = null;
            to = null;
        }
        return new SearchFilters(code != null && STATES.contains(code) ? code : null, min, max, from, to,
                norm != null && norms.contains(norm) ? norm : null);
    }

    /**
     * Contract conditions apply to contracts only: norms have no state and no value, and a
     * question about contracts often needs the rule too. Null when there is nothing to filter.
     */
    public Filter.@Nullable Expression toExpression() {
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        List<Op> conditions = new ArrayList<>();
        if (state != null) {
            conditions.add(b.eq("state", state));
        }
        if (minValue != null) {
            conditions.add(b.gte("totalValue", minValue.doubleValue()));
        }
        if (maxValue != null) {
            conditions.add(b.lte("totalValue", maxValue.doubleValue()));
        }
        if (signedFrom != null) {
            conditions.add(b.gte("signedOnDay", signedFrom.toEpochDay()));
        }
        if (signedTo != null) {
            conditions.add(b.lte("signedOnDay", signedTo.toEpochDay()));
        }
        if (conditions.isEmpty() && norm == null) {
            return null;
        }
        Op contracts = b.eq("source", "pncp");
        for (Op condition : conditions) {
            contracts = b.and(contracts, condition);
        }
        Op norms = b.eq("source", "norm");
        if (norm != null) {
            norms = b.and(norms, b.eq("norm", norm));
        }
        return b.or(contracts, norms).build();
    }
}
