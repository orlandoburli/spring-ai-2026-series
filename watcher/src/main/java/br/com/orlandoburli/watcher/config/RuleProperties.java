package br.com.orlandoburli.watcher.config;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** When a contract or a supplier is worth a second look. No model decides this. */
@ConfigurationProperties("watcher.rules")
public record RuleProperties(@DefaultValue("5") BigDecimal categoryMultiple,
        @DefaultValue("5") long minCategoryContracts, @DefaultValue("0.5") BigDecimal supplierShare,
        @DefaultValue("2") long minSupplierContracts, @DefaultValue("5") int maxFlags) {
}
