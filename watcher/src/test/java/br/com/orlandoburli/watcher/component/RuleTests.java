package br.com.orlandoburli.watcher.component;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.orlandoburli.watcher.Activity;
import br.com.orlandoburli.watcher.config.RuleProperties;

class RuleTests {

    private final RuleProperties rules = new RuleProperties(new BigDecimal("5"), 5, new BigDecimal("0.5"), 2, 5);

    @Test
    void aContractFarAboveItsCategoryIsFlagged() {
        var flags = new LargeContractRule(rules).apply(Activity.withOneLargeContract());

        assertThat(flags).singleElement().satisfies(flag -> {
            assertThat(flag.contractIds()).containsExactly("big");
            assertThat(flag.facts()).contains("9.0 times").contains("other 9 contracts");
        });
    }

    @Test
    void aSupplierWithMostOfTheValueIsFlagged() {
        var flags = new DominantSupplierRule(rules).apply(Activity.withOneLargeContract());

        assertThat(flags).singleElement().satisfies(flag -> {
            assertThat(flag.contractIds()).containsExactly("big", "small");
            assertThat(flag.facts()).contains("Acme holds 56%");
        });
    }

    @Test
    void nothingStandsOutInAnOrdinaryPeriod() {
        var activity = Activity.ordinary();

        assertThat(List.of(new LargeContractRule(rules), new DominantSupplierRule(rules)))
            .allSatisfy(rule -> assertThat(rule.apply(activity)).isEmpty());
    }
}
