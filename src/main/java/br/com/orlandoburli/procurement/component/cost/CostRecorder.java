package br.com.orlandoburli.procurement.component.cost;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.MeterRegistry;

import br.com.orlandoburli.procurement.model.cost.CallCost;
import br.com.orlandoburli.procurement.model.cost.CostReading;
import br.com.orlandoburli.procurement.model.cost.Stage;

/** Counts the cost of a call, adds it to the question and announces it. */
@Component
public class CostRecorder {

    private static final Log log = LogFactory.getLog(CostRecorder.class);

    private final UsageReader reader;
    private final CostLedger ledger;
    private final MeterRegistry meters;
    private final ApplicationEventPublisher events;

    public CostRecorder(UsageReader reader, CostLedger ledger, MeterRegistry meters,
            ApplicationEventPublisher events) {
        this.reader = reader;
        this.ledger = ledger;
        this.meters = meters;
        this.events = events;
    }

    public void record(@Nullable String model, Stage stage, @Nullable Usage usage) {
        String name = model == null || model.isBlank() ? "unknown" : model;
        CostReading cost = reader.read(usage).orElse(null);
        if (cost == null || usage == null) {
            log.warn("No cost in the response of " + name + " at " + stage.key());
            meters.counter("procurement.cost.missing", "model", name, "stage", stage.key()).increment();
            return;
        }
        add(new CallCost(name, stage, tokens(usage.getPromptTokens()), tokens(usage.getCompletionTokens()), cost));
    }

    /** A cost another service reports, such as the watcher's. Tokens stay with that service. */
    public void remote(String model, Stage stage, CostReading cost) {
        add(new CallCost(model, stage, 0, 0, cost));
    }

    private void add(CallCost call) {
        CostReading cost = call.cost();
        String[] tags = { "model", call.model(), "stage", call.stage().key(), "billing_source", cost.billingSource() };
        meters.counter("procurement.cost", tags).increment(cost.usd().doubleValue());
        meters.counter("procurement.cost.list", tags).increment(cost.listUsd().doubleValue());
        ledger.current().ifPresent(question -> question.add(call));
        events.publishEvent(call);
    }

    private static long tokens(@Nullable Integer count) {
        return count == null ? 0 : count;
    }
}
