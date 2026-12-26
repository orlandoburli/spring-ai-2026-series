package br.com.orlandoburli.watcher.component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.watcher.config.RuleProperties;
import br.com.orlandoburli.watcher.model.Flag;
import br.com.orlandoburli.watcher.model.assistant.AgencyActivity;
import br.com.orlandoburli.watcher.model.assistant.ContractSummary;

/** A contract many times the average of the agency's other contracts in its category. */
@Component
@Order(1)
public class LargeContractRule implements FlagRule {

    private final RuleProperties rules;

    public LargeContractRule(RuleProperties rules) {
        this.rules = rules;
    }

    @Override
    public List<Flag> apply(AgencyActivity activity) {
        return activity.largest()
            .contracts()
            .stream()
            .map(contract -> flag(contract, activity))
            .flatMap(Optional::stream)
            .toList();
    }

    private Optional<Flag> flag(ContractSummary contract, AgencyActivity activity) {
        BigDecimal value = contract.totalValue();
        return activity.categories()
            .categories()
            .stream()
            .filter(total -> value != null && Objects.equals(total.category(), contract.category()))
            .filter(total -> total.contractCount() >= rules.minCategoryContracts())
            .findFirst()
            .flatMap(total -> {
                BigDecimal others = total.totalValue()
                    .subtract(Objects.requireNonNull(value))
                    .divide(BigDecimal.valueOf(total.contractCount() - 1), 2, RoundingMode.HALF_UP);
                if (others.signum() <= 0 || value.compareTo(others.multiply(rules.categoryMultiple())) < 0) {
                    return Optional.empty();
                }
                return Optional.of(new Flag("large-contract", List.of(contract.controlNumber()),
                        """
                        Contract %s (%s, supplier %s) is worth BRL %s, %s times the BRL %s average of the \
                        other %d contracts in the category %s. Subject: %s""".formatted(contract.controlNumber(), contract.category(),
                                contract.supplier(), value.toPlainString(),
                                value.divide(others, 1, RoundingMode.HALF_UP), others.toPlainString(),
                                total.contractCount() - 1, total.category(), contract.subject())));
            });
    }
}
