package br.com.orlandoburli.procurement.config;

import java.time.Duration;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import br.com.orlandoburli.procurement.model.cost.Stage;

/**
 * Limits around the model provider. The helper stages (all but the answer and the judge) run
 * with this reasoning effort; an empty value leaves the model's own default.
 */
@ConfigurationProperties("procurement.model")
public record ModelCallProperties(@DefaultValue("16") int maxConcurrentCalls,
        @DefaultValue Map<Stage, Duration> timeouts, @DefaultValue("none") String helperReasoningEffort) {

    public Duration timeout(Stage stage) {
        return timeouts.getOrDefault(stage, Duration.ofSeconds(60));
    }
}
