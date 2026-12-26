package br.com.orlandoburli.watcher.model.assistant;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

public record SupplierTotal(String taxId, @Nullable String name, long contractCount, BigDecimal totalValue) {
}
