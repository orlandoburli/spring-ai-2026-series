package br.com.orlandoburli.procurement.model.tool;

import java.math.BigDecimal;

public record CategoryTotal(String category, long contractCount, BigDecimal totalValue) {
}
