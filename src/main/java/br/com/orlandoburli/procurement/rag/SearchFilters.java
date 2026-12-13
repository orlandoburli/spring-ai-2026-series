package br.com.orlandoburli.procurement.rag;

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
record SearchFilters(
        @Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Nullable String uf,
        @Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Nullable BigDecimal valorMinimo,
        @Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Nullable BigDecimal valorMaximo,
        @Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Nullable LocalDate assinadoDesde,
        @Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Nullable LocalDate assinadoAte,
        @Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Nullable String norma) {

    private static final Set<String> STATES = Set.of("AC", "AL", "AM", "AP", "BA", "CE", "DF", "ES", "GO",
            "MA", "MG", "MS", "MT", "PA", "PB", "PE", "PI", "PR", "RJ", "RN", "RO", "RR", "RS", "SC", "SE",
            "SP", "TO");

    /** Drops what cannot be right, so a bad field makes the search wider, never narrower. */
    SearchFilters validated(Set<String> norms) {
        String state = uf == null ? null : uf.strip().toUpperCase(Locale.ROOT);
        BigDecimal min = valorMinimo != null && valorMinimo.signum() > 0 ? valorMinimo : null;
        BigDecimal max = valorMaximo != null && valorMaximo.signum() > 0 ? valorMaximo : null;
        if (min != null && max != null && min.compareTo(max) > 0) {
            min = null;
            max = null;
        }
        LocalDate from = assinadoDesde;
        LocalDate to = assinadoAte;
        if (from != null && to != null && from.isAfter(to)) {
            from = null;
            to = null;
        }
        return new SearchFilters(state != null && STATES.contains(state) ? state : null, min, max, from, to,
                norma != null && norms.contains(norma) ? norma : null);
    }

    /**
     * Contract conditions apply to contracts only: norms have no state and no value, and a
     * question about contracts often needs the rule too. Null when there is nothing to filter.
     */
    Filter.@Nullable Expression toExpression() {
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        List<Op> conditions = new ArrayList<>();
        if (uf != null) {
            conditions.add(b.eq("uf", uf));
        }
        if (valorMinimo != null) {
            conditions.add(b.gte("valorGlobal", valorMinimo.doubleValue()));
        }
        if (valorMaximo != null) {
            conditions.add(b.lte("valorGlobal", valorMaximo.doubleValue()));
        }
        if (assinadoDesde != null) {
            conditions.add(b.gte("dataAssinaturaDia", assinadoDesde.toEpochDay()));
        }
        if (assinadoAte != null) {
            conditions.add(b.lte("dataAssinaturaDia", assinadoAte.toEpochDay()));
        }
        if (conditions.isEmpty() && norma == null) {
            return null;
        }
        Op contracts = b.eq("source", "pncp");
        for (Op condition : conditions) {
            contracts = b.and(contracts, condition);
        }
        Op norms = b.eq("source", "norma");
        if (norma != null) {
            norms = b.and(norms, b.eq("norma", norma));
        }
        return b.or(contracts, norms).build();
    }
}
