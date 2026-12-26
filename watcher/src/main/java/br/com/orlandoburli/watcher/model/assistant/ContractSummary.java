package br.com.orlandoburli.watcher.model.assistant;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

public record ContractSummary(String controlNumber, @Nullable String supplier, @Nullable String supplierTaxId,
        @Nullable String subject, @Nullable BigDecimal totalValue, @Nullable String category) {
}
