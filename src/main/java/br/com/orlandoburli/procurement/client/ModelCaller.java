package br.com.orlandoburli.procurement.client;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Component;

import com.openai.errors.InternalServerException;
import com.openai.errors.OpenAIIoException;
import com.openai.errors.OpenAIRetryableException;
import com.openai.errors.RateLimitException;

import io.micrometer.core.instrument.MeterRegistry;

/**
 * Makes one model call, again if the failure may pass. Retried: rate limits, server errors and
 * timeouts. A bad request fails the same way every time, so it fails at once.
 */
@Component
public class ModelCaller {

    private final AtomicInteger waiting = new AtomicInteger();

    public ModelCaller(MeterRegistry meters) {
        meters.gauge("procurement.model.calls.waiting", waiting);
    }

    /** Called before queuing for a permit; `call` takes itself off the count. */
    public void queued() {
        waiting.incrementAndGet();
    }

    @Retryable(includes = { RateLimitException.class, InternalServerException.class, OpenAIIoException.class,
            OpenAIRetryableException.class }, maxRetries = 3, delay = 500, multiplier = 2, jitter = 200)
    @ConcurrencyLimit(limitString = "${procurement.model.max-concurrent-calls:16}")
    public ChatClientResponse call(ChatClientRequest request, Supplier<ChatClientResponse> call,
            AtomicInteger attempts) {
        if (attempts.getAndIncrement() == 0) {
            waiting.decrementAndGet();
        }
        return call.get();
    }
}
