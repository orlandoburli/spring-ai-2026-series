package br.com.orlandoburli.procurement.model.ratelimit;

import java.math.BigDecimal;

/** One client's hour: the allowance and what is left of it, which can be below zero. */
public record ClientAllowance(String clientId, BigDecimal hourlyUsd, BigDecimal remainingUsd) {
}
