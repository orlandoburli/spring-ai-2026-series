package br.com.orlandoburli.procurement.client;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.core.Ordered;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.util.retry.Retry;

import br.com.orlandoburli.procurement.model.cost.Stage;

/**
 * Sits next to the model, inside the tool loop, so a retry repeats one model call and never a
 * tool. A stream is retried only while nothing was sent yet.
 */
public class ModelCallAdvisor implements CallAdvisor, StreamAdvisor {

    private final ModelCaller caller;
    private final Stage stage;
    private final StageOptions options;
    private final @Nullable FallbackModel fallback;
    private final StreamCost cost;

    ModelCallAdvisor(ModelCaller caller, Stage stage, StageOptions options, @Nullable FallbackModel fallback,
            StreamCost cost) {
        this.cost = cost;
        this.caller = caller;
        this.stage = stage;
        this.options = options;
        this.fallback = fallback;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        ChatClientRequest timed = RequestOptions.of(request, options);
        try {
            return attempt(timed, chain);
        }
        catch (RuntimeException e) {
            if (fallback == null) {
                throw e;
            }
            var other = fallback.replace(timed, e).orElseThrow(() -> Failures.unavailable(e));
            try {
                return attempt(other, chain);
            }
            catch (RuntimeException again) {
                throw Failures.unavailable(again);
            }
        }
    }

    private ChatClientResponse attempt(ChatClientRequest request, CallAdvisorChain chain) {
        caller.queued();
        return caller.call(request,
                () -> CurrentStage.during(stage, () -> chain.copy(this).nextCall(request)), new AtomicInteger());
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        ChatClientRequest timed = RequestOptions.streaming(RequestOptions.of(request, options));
        var sent = new AtomicInteger();
        return Flux.defer(() -> cost.record(stage, chain.copy(this).nextStream(timed)))
            .doOnNext(response -> sent.incrementAndGet())
            .retryWhen(Retry.backoff(3, Duration.ofMillis(500))
                .filter(e -> sent.get() == 0 && Failures.transientOne(e))
                .onRetryExhaustedThrow((spec, signal) -> signal.failure()));
    }

    @Override
    public String getName() {
        return "model-call-" + stage.key();
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE - 100;
    }
}
