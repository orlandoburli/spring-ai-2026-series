package br.com.orlandoburli.watcher.model.assistant;

import java.math.BigDecimal;

public record CategoryTotal(String category, long contractCount, BigDecimal totalValue) {
}
