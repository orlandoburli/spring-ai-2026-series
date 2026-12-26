package br.com.orlandoburli.procurement.component.tracing;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;

/**
 * The W3C trace headers of the current span, for the clients Spring does not instrument:
 * without them the other service starts a trace of its own.
 */
@Component
public class TraceHeaders {

    private final ObjectProvider<Tracer> tracer;
    private final ObjectProvider<Propagator> propagator;

    public TraceHeaders(ObjectProvider<Tracer> tracer, ObjectProvider<Propagator> propagator) {
        this.tracer = tracer;
        this.propagator = propagator;
    }

    /** Call it on the thread that holds the span. */
    public Map<String, String> current() {
        var headers = new HashMap<String, String>();
        var tracing = tracer.getIfAvailable();
        var format = propagator.getIfAvailable();
        var span = tracing == null ? null : tracing.currentSpan();
        if (span != null && format != null) {
            format.inject(span.context(), headers, (carrier, name, value) -> headers.put(name, value));
        }
        return headers;
    }
}
