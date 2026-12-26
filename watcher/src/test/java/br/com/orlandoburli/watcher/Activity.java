package br.com.orlandoburli.watcher;

import java.math.BigDecimal;
import java.util.List;

import br.com.orlandoburli.watcher.model.assistant.AgencyActivity;
import br.com.orlandoburli.watcher.model.assistant.Categories;
import br.com.orlandoburli.watcher.model.assistant.CategoryTotal;
import br.com.orlandoburli.watcher.model.assistant.ContractSummary;
import br.com.orlandoburli.watcher.model.assistant.Contracts;
import br.com.orlandoburli.watcher.model.assistant.SupplierTotal;
import br.com.orlandoburli.watcher.model.assistant.Suppliers;

/** Fixtures: ten service contracts, 1800 in total, one of them 900. */
public final class Activity {

    private Activity() {
    }

    public static AgencyActivity withOneLargeContract() {
        return activity(List.of(contract("big", "900"), contract("small", "100")), "1800", "1000");
    }

    public static AgencyActivity ordinary() {
        return activity(List.of(contract("a", "120"), contract("b", "100")), "1000", "220");
    }

    private static AgencyActivity activity(List<ContractSummary> largest, String total, String topSupplier) {
        return new AgencyActivity(new Contracts(largest),
                new Categories(List.of(new CategoryTotal("Services", 10, new BigDecimal(total)))),
                new Suppliers(List.of(new SupplierTotal("1", "Acme", 2, new BigDecimal(topSupplier)))));
    }

    private static ContractSummary contract(String id, String value) {
        return new ContractSummary(id, "Acme", "1", "Cleaning", new BigDecimal(value), "Services");
    }
}
