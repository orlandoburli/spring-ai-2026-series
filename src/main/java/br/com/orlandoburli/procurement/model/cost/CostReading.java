package br.com.orlandoburli.procurement.model.cost;

import java.math.BigDecimal;

/**
 * The cost fields of one response. `usd` is what was charged; `listUsd` is the list price,
 * which is the only non-zero figure when a subscription pays.
 */
public record CostReading(BigDecimal usd, BigDecimal listUsd, String billingSource) {
}
