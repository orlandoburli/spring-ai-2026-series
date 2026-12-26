package br.com.orlandoburli.procurement.model.tool;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SupplierTotal(String taxId, @Nullable String name, long contractCount, BigDecimal totalValue) {
}
