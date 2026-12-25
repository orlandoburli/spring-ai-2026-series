package br.com.orlandoburli.procurement.client;

import java.util.Optional;

import org.springframework.ai.chat.client.ChatClientRequest;

import br.com.orlandoburli.procurement.component.rag.DegradationPolicy;
import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.model.cost.Stage;

/** The second allowed model, tried once when the answering model is unavailable. */
final class FallbackModel {

    private final ModelProperties models;
    private final DegradationPolicy degradation;

    FallbackModel(ModelProperties models, DegradationPolicy degradation) {
        this.models = models;
        this.degradation = degradation;
    }

    /** The same request for the other model, or empty when there is no other to try. */
    Optional<ChatClientRequest> replace(ChatClientRequest request, Throwable failure) {
        var options = request.prompt().getOptions();
        String other = models.allowed().stream().skip(1).findFirst().orElse(null);
        if (!Failures.modelUnavailable(failure) || other == null || options == null
                || other.equals(options.getModel())) {
            return Optional.empty();
        }
        degradation.degraded(Stage.ANSWER, failure);
        return Optional.of(RequestOptions.withModel(request, other));
    }
}
