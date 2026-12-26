package br.com.orlandoburli.procurement.model.tool;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Totals(long contractCount, BigDecimal totalValue, @Nullable BigDecimal medianValue,
        @Nullable LocalDate firstSigned, @Nullable LocalDate lastSigned,
        List<String> loadedPublications) implements ToolResult {
}
