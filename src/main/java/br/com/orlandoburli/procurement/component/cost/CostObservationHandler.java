package br.com.orlandoburli.procurement.component.cost;

import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.ai.embedding.observation.EmbeddingModelObservationContext;
import org.springframework.stereotype.Component;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;

import br.com.orlandoburli.procurement.client.CurrentStage;
import br.com.orlandoburli.procurement.model.cost.Stage;

/** Hands every finished model call to the recorder. */
@Component
public class CostObservationHandler implements ObservationHandler<Observation.Context> {

    private final CostRecorder recorder;

    public CostObservationHandler(CostRecorder recorder) {
        this.recorder = recorder;
    }

    @Override
    public boolean supportsContext(Observation.Context context) {
        return context instanceof ChatModelObservationContext
                || context instanceof EmbeddingModelObservationContext;
    }

    private static boolean streamed(ChatModelObservationContext context) {
        return context.getRequest().getOptions() instanceof OpenAiChatOptions options
                && options.getStreamOptions() != null;
    }

    @Override
    public void onStop(Observation.Context context) {
        // Streams are priced from their chunks, by StreamCost.
        if (context instanceof ChatModelObservationContext chat && chat.getResponse() != null && !streamed(chat)) {
            var metadata = chat.getResponse().getMetadata();
            recorder.record(metadata.getModel(), CurrentStage.orAnswer(), metadata.getUsage());
        }
        if (context instanceof EmbeddingModelObservationContext embedding && embedding.getResponse() != null) {
            var metadata = embedding.getResponse().getMetadata();
            recorder.record(metadata.getModel(), Stage.EMBEDDING, metadata.getUsage());
        }
    }
}
