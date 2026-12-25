package br.com.orlandoburli.procurement.component.rag;

import br.com.orlandoburli.procurement.component.cost.CostLedger;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/** A degradation policy for tests, counting nowhere. */
public final class Degradations {

    private Degradations() {
    }

    public static DegradationPolicy none() {
        return new DegradationPolicy(new SimpleMeterRegistry(), new CostLedger());
    }
}
