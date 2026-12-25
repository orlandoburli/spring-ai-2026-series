package br.com.orlandoburli.procurement.eval;

import java.time.Instant;
import java.util.Locale;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

/** What a run cost, and the cost dashboard over its time range. */
record EvalSpend(double listUsd, double chargedUsd, Instant from, Instant to) {

    static EvalSpend since(Instant from, MeterRegistry meters) {
        return new EvalSpend(total(meters, "procurement.cost.list"), total(meters, "procurement.cost"), from,
                Instant.now());
    }

    private static double total(MeterRegistry meters, String name) {
        return meters.find(name).counters().stream().mapToDouble(Counter::count).sum();
    }

    /** The dashboard has this run's numbers when it ran with OTLP_ENABLED=true. */
    String line() {
        return String.format(Locale.ROOT, "Cost: $%.4f at list price, $%.4f charged. "
                + "[Cost dashboard](http://localhost:3000/d/procurement-cost?from=%d&to=%d)",
                listUsd, chargedUsd, from.toEpochMilli(), to.toEpochMilli());
    }
}
