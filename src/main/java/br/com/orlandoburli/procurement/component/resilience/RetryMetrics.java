package br.com.orlandoburli.procurement.component.resilience;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.context.event.EventListener;
import org.springframework.resilience.retry.MethodRetryEvent;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.MeterRegistry;

/** Counts the model calls that are tried again. */
@Component
public class RetryMetrics {

    private final MeterRegistry meters;

    public RetryMetrics(MeterRegistry meters) {
        this.meters = meters;
    }

    @EventListener
    public void on(MethodRetryEvent event) {
        Object[] arguments = event.getSource().getArguments();
        if (event.isRetryAborted() || arguments.length == 0
                || !(arguments[0] instanceof ChatClientRequest request)) {
            return;
        }
        var options = request.prompt().getOptions();
        String model = options == null || options.getModel() == null ? "unknown" : options.getModel();
        meters.counter("procurement.model.retries", "model", model, "reason",
                event.getFailure().getClass().getSimpleName())
            .increment();
    }
}
