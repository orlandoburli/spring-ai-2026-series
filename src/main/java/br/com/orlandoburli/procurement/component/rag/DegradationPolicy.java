package br.com.orlandoburli.procurement.component.rag;

import java.util.function.Supplier;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.MeterRegistry;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import br.com.orlandoburli.procurement.component.cost.CostLedger;
import br.com.orlandoburli.procurement.component.cost.QuestionLedger;
import br.com.orlandoburli.procurement.model.cost.Stage;

/**
 * What happens when a stage's model call fails for good: the stage is skipped or replaced,
 * and the failure is counted, so it cannot hide behind answers that still look fine.
 */
@Component
public class DegradationPolicy {

    private static final Log log = LogFactory.getLog(DegradationPolicy.class);

    private final MeterRegistry meters;
    private final CostLedger ledger;

    public DegradationPolicy(MeterRegistry meters, CostLedger ledger) {
        this.meters = meters;
        this.ledger = ledger;
    }

    public <T> T orElse(Stage stage, Supplier<T> call, Supplier<T> fallback) {
        try {
            return call.get();
        }
        catch (RuntimeException e) {
            degraded(stage, e);
            return fallback.get();
        }
    }

    public void degraded(Stage stage, Throwable failure) {
        log.warn("Degraded at " + stage.key() + ": " + failure.getClass().getSimpleName());
        meters.counter("procurement.degraded", "stage", stage.key()).increment();
        ledger.current().ifPresent(question -> question.degraded(stage));
    }
}
