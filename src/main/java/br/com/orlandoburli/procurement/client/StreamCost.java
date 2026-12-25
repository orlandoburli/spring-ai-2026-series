package br.com.orlandoburli.procurement.client;

import org.jspecify.annotations.Nullable;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Component;

import reactor.core.publisher.Flux;

import br.com.orlandoburli.procurement.component.cost.CostRecorder;
import br.com.orlandoburli.procurement.model.cost.Stage;

/**
 * The cost of a streamed call. Spring AI's aggregated response loses the provider's usage
 * object, so it is taken from the chunk that carries it.
 */
@Component
public class StreamCost {

    private final CostRecorder recorder;

    public StreamCost(CostRecorder recorder) {
        this.recorder = recorder;
    }

    Flux<ChatClientResponse> record(Stage stage, Flux<ChatClientResponse> chunks) {
        var priced = new AtomicReference<ChatResponse>();
        return chunks.doOnNext(chunk -> keep(chunk.chatResponse(), priced))
            .doOnComplete(() -> {
                ChatResponse last = priced.get();
                if (last == null) {
                    recorder.record(null, stage, null);
                }
                else {
                    recorder.record(last.getMetadata().getModel(), stage, last.getMetadata().getUsage());
                }
            });
    }

    private static void keep(@Nullable ChatResponse chunk, AtomicReference<ChatResponse> priced) {
        if (chunk != null && chunk.getMetadata().getUsage() instanceof Usage usage && usage.getNativeUsage() != null) {
            priced.set(chunk);
        }
    }
}
