package br.com.orlandoburli.watcher.component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.watcher.config.RuleProperties;
import br.com.orlandoburli.watcher.model.Flag;
import br.com.orlandoburli.watcher.model.assistant.AgencyActivity;
import br.com.orlandoburli.watcher.model.assistant.CategoryTotal;
import br.com.orlandoburli.watcher.model.assistant.ContractSummary;
import br.com.orlandoburli.watcher.model.assistant.SupplierTotal;

/** One supplier taking most of what the agency signed in the period. */
@Component
@Order(2)
public class DominantSupplierRule implements FlagRule {

    private final RuleProperties rules;

    public DominantSupplierRule(RuleProperties rules) {
        this.rules = rules;
    }

    @Override
    public List<Flag> apply(AgencyActivity activity) {
        BigDecimal signed = activity.categories()
            .categories()
            .stream()
            .map(CategoryTotal::totalValue)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        return activity.suppliers()
            .suppliers()
            .stream()
            .limit(1)
            .filter(top -> top.contractCount() >= rules.minSupplierContracts() && signed.signum() > 0)
            .filter(top -> top.totalValue().compareTo(signed.multiply(rules.supplierShare())) >= 0)
            .map(top -> flag(top, signed, activity))
            .filter(flag -> !flag.contractIds().isEmpty())
            .toList();
    }

    private static Flag flag(SupplierTotal top, BigDecimal signed, AgencyActivity activity) {
        List<String> ids = activity.largest()
            .contracts()
            .stream()
            .filter(contract -> Objects.equals(contract.supplierTaxId(), top.taxId()))
            .map(ContractSummary::controlNumber)
            .toList();
        BigDecimal percent = top.totalValue().movePointRight(2).divide(signed, 0, RoundingMode.HALF_UP);
        return new Flag("dominant-supplier", ids,
                """
                Supplier %s holds %s%% of the value the agency signed in the period: BRL %s of BRL %s, \
                in %d contracts. Among the largest: %s""".formatted(top.name(), percent, top.totalValue().toPlainString(),
                        signed.toPlainString(), top.contractCount(), String.join(", ", ids)));
    }
}
