package br.com.orlandoburli.procurement.service;

import java.util.function.Supplier;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import reactor.core.publisher.Flux;

import br.com.orlandoburli.procurement.component.cost.CostLedger;
import br.com.orlandoburli.procurement.component.cost.QuestionLedger;
import br.com.orlandoburli.procurement.component.cost.QuestionReport;
import br.com.orlandoburli.procurement.component.ratelimit.Allowance;
import br.com.orlandoburli.procurement.component.security.CurrentClient;
import br.com.orlandoburli.procurement.model.cost.Metered;

/** Checks the budget, opens the question's ledger and reports it at the end. */
@Service
@Profile("!worker")
public class QuestionMeter {

    private final BudgetService budget;
    private final CostLedger ledger;
    private final QuestionReport report;

    private final CurrentClient client;
    private final Allowance allowance;

    public QuestionMeter(BudgetService budget, CostLedger ledger, QuestionReport report, CurrentClient client,
            Allowance allowance) {
        this.budget = budget;
        this.ledger = ledger;
        this.report = report;
        this.client = client;
        this.allowance = allowance;
    }

    public <T> Metered<T> measure(String sessionId, Supplier<T> question) {
        String caller = admit();
        QuestionLedger open = ledger.open(sessionId, caller);
        try {
            T result = question.get();
            return new Metered<>(result, open.usage(), open.isDegraded());
        }
        finally {
            report.finished(open);
            ledger.close();
        }
    }

    /** The limits are checked at once, so a refusal is a 429 and not a broken stream. */
    public <T> Flux<T> measure(String sessionId, Flux<T> stream) {
        String caller = admit();
        return Flux.defer(() -> {
            var open = new QuestionLedger(sessionId, caller);
            return stream.doFinally(signal -> report.finished(open))
                .contextWrite(context -> context.put(CostLedger.KEY, open));
        });
    }

    private String admit() {
        budget.check();
        String caller = client.id();
        allowance.require(caller);
        return caller;
    }
}
