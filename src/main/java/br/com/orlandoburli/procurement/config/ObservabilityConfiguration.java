package br.com.orlandoburli.procurement.config;

import java.util.List;

import org.springframework.boot.micrometer.metrics.autoconfigure.MeterRegistryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationFilter;

/**
 * A tag on every metric, and no text in any span: questions and documents can hold personal
 * data. The session id is a span attribute only (see QuestionReport), never a metric tag.
 */
@Configuration
public class ObservabilityConfiguration {

    /** Attributes that hold, or can hold, what a person typed or a document says. */
    private static final List<String> TEXT = List.of("db.vector.query.content",
            "db.vector.query.response.documents", "gen_ai.prompt", "gen_ai.completion",
            "spring.ai.chat.client.conversation.id", "spring.ai.tool.call.arguments",
            "spring.ai.tool.call.result");

    @Bean
    MeterRegistryCustomizer<MeterRegistry> applicationTag() {
        return registry -> registry.config().commonTags("application", "procurement");
    }

    @Bean
    ObservationFilter withoutText() {
        return context -> {
            TEXT.forEach(context::removeHighCardinalityKeyValue);
            return context;
        };
    }
}
