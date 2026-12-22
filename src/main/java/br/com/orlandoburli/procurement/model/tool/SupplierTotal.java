package br.com.orlandoburli.procurement.model.tool;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

public record SupplierTotal(String taxId, @Nullable String name, long contractCount, BigDecimal totalValue) {
}
