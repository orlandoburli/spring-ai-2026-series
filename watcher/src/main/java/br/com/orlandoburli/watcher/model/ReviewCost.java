package br.com.orlandoburli.watcher.model;

import java.math.BigDecimal;

/** What the task's model calls cost: charged, and at list price. */
public record ReviewCost(int modelCalls, BigDecimal usd, BigDecimal listUsd) {

    public static ReviewCost none() {
        return new ReviewCost(0, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public ReviewCost plus(ReviewCost other) {
        return new ReviewCost(modelCalls + other.modelCalls, usd.add(other.usd), listUsd.add(other.listUsd));
    }
}
