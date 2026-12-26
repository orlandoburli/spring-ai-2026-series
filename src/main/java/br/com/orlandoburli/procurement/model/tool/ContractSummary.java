package br.com.orlandoburli.procurement.model.tool;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ContractSummary(String controlNumber, @Nullable String supplier, @Nullable String supplierTaxId,
        @Nullable String subject, @Nullable BigDecimal totalValue, @Nullable LocalDate signedOn,
        @Nullable String category) {
}
