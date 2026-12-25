package br.com.orlandoburli.procurement.service;

import java.util.function.Supplier;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import reactor.core.publisher.Flux;

import br.com.orlandoburli.procurement.component.cost.CostLedger;
import br.com.orlandoburli.procurement.component.cost.QuestionLedger;
import br.com.orlandoburli.procurement.component.cost.QuestionReport;
import br.com.orlandoburli.procurement.model.cost.Metered;

/** Checks the budget, opens the question's ledger and reports it at the end. */
@Service
@Profile("!worker")
public class QuestionMeter {

    private final BudgetService budget;
    private final CostLedger ledger;
    private final QuestionReport report;

    public QuestionMeter(BudgetService budget, CostLedger ledger, QuestionReport report) {
        this.budget = budget;
        this.ledger = ledger;
        this.report = report;
    }

    public <T> Metered<T> measure(String sessionId, Supplier<T> question) {
        budget.check();
        QuestionLedger open = ledger.open(sessionId);
        try {
            T result = question.get();
            return new Metered<>(result, open.usage(), open.isDegraded());
        }
        finally {
            report.finished(open);
            ledger.close();
        }
    }

    /** The budget is checked at once, so an exhausted one is a 429 and not a broken stream. */
    public <T> Flux<T> measure(String sessionId, Flux<T> stream) {
        budget.check();
        return Flux.defer(() -> {
            var open = new QuestionLedger(sessionId);
            return stream.doFinally(signal -> report.finished(open))
                .contextWrite(context -> context.put(CostLedger.KEY, open));
        });
    }
}
