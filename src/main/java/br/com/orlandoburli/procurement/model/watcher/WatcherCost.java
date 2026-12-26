package br.com.orlandoburli.procurement.model.watcher;

import java.math.BigDecimal;

/** What the watcher's model calls cost for one task. */
public record WatcherCost(int modelCalls, BigDecimal usd, BigDecimal listUsd) {
}
