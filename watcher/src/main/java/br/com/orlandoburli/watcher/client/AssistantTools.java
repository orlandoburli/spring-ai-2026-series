package br.com.orlandoburli.watcher.client;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.Map;

import org.springframework.stereotype.Component;

import br.com.orlandoburli.watcher.exception.ReviewException;
import br.com.orlandoburli.watcher.model.assistant.Agencies;
import br.com.orlandoburli.watcher.model.assistant.Agency;
import br.com.orlandoburli.watcher.model.assistant.AgencyActivity;
import br.com.orlandoburli.watcher.model.assistant.Categories;
import br.com.orlandoburli.watcher.model.assistant.Contracts;
import br.com.orlandoburli.watcher.model.assistant.Suppliers;

/** The four tools the watcher may use. It has no way to call {@code ask}. */
@Component
public class AssistantTools {

    /** A CNPJ as digits, or an agency name resolved to the match with most contracts. */
    public Agency agency(ToolCalls calls, String agency) {
        String digits = agency.replaceAll("[./-]", "");
        if (digits.matches("\\d{14}")) {
            return new Agency(digits, agency, 0);
        }
        return calls.call("find-agencies", Map.of("name", agency), Agencies.class)
            .agencies()
            .stream()
            .max(Comparator.comparingLong(Agency::contractCount))
            .orElseThrow(() -> new ReviewException("No agency matches " + agency));
    }

    public AgencyActivity activity(ToolCalls calls, String cnpj, LocalDate from, LocalDate to) {
        Map<String, Object> period = Map.of("agencyCnpj", cnpj, "from", from.toString(), "to", to.toString());
        return new AgencyActivity(calls.call("largest-contracts", period, Contracts.class),
                calls.call("contracts-by-category", period, Categories.class),
                calls.call("top-suppliers", period, Suppliers.class));
    }
}
