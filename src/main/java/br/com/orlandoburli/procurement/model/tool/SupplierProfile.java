package br.com.orlandoburli.procurement.model.tool;

import java.math.BigDecimal;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SupplierProfile(String taxId, @Nullable String name, long contractCount, BigDecimal totalValue, long agencyCount,
        List<String> topAgencies) {
}
