package br.com.orlandoburli.procurement.config;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** What may be charged to the balance in one day. */
@ConfigurationProperties("procurement.budget")
public record BudgetProperties(@DefaultValue("1.00") BigDecimal dailyUsd) {
}
