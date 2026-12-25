package br.com.orlandoburli.procurement.client;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.component.rag.DegradationPolicy;
import br.com.orlandoburli.procurement.config.ModelCallProperties;
import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.model.cost.Stage;

/** The advisor of each stage: its timeout and effort, and for the answer a fallback model. */
@Component
@Profile("!worker")
public class ModelCallAdvisors {

    private final ModelCaller caller;
    private final ModelCallProperties properties;
    private final FallbackModel fallback;
    private final StreamCost stream;

    public ModelCallAdvisors(ModelCaller caller, ModelCallProperties properties, ModelProperties models,
            DegradationPolicy degradation, StreamCost stream) {
        this.stream = stream;
        this.caller = caller;
        this.properties = properties;
        this.fallback = new FallbackModel(models, degradation);
    }

    public ModelCallAdvisor at(Stage stage) {
        boolean helper = stage != Stage.ANSWER && stage != Stage.JUDGE;
        return new ModelCallAdvisor(caller, stage,
                new StageOptions(properties.timeout(stage), helper ? properties.helperReasoningEffort() : ""),
                stage == Stage.ANSWER ? fallback : null, stream);
    }
}
