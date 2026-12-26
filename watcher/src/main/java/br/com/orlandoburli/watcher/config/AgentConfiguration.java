package br.com.orlandoburli.watcher.config;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.a2aproject.sdk.spec.Artifact;
import org.a2aproject.sdk.spec.DataPart;
import org.springframework.ai.agent.a2a.server.ConvertingAgent;
import org.springframework.ai.agent.a2a.server.autoconfigure.AdvertisedAgent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.micrometer.context.ContextExecutorService;
import io.micrometer.context.ContextSnapshotFactory;
import tools.jackson.databind.json.JsonMapper;

import br.com.orlandoburli.watcher.agent.ContractReviewAgent;
import br.com.orlandoburli.watcher.agent.TracedAgent;
import br.com.orlandoburli.watcher.model.ReviewReport;

/** Serves the agent over A2A. The report's cost also travels as the artifact's metadata. */
// The A2A auto-configuration picks the executor bean by its name.
@Configuration(proxyBeanMethods = false)
public class AgentConfiguration {

    @Bean(destroyMethod = "close")
    ExecutorService executor() {
        // The task runs on another thread; the request's trace goes with it.
        return ContextExecutorService.wrap(Executors.newVirtualThreadPerTaskExecutor(),
                ContextSnapshotFactory.builder().build()::captureAll);
    }

    @Bean
    AdvertisedAgent contractWatcher(ContractReviewAgent agent, WatcherProperties properties,
            ExecutorService executor, JsonMapper json) {
        var converted = ConvertingAgent.builder(agent)
            .outputConverter((report, context) -> List.of(artifact(report, json)))
            .build();
        return AdvertisedAgent.of(AgentCards.of(properties), new TracedAgent(converted), executor);
    }

    static Artifact artifact(ReviewReport report, JsonMapper json) {
        return Artifact.builder()
            .artifactId(UUID.randomUUID().toString())
            .name("review-report")
            .parts(new DataPart(json.convertValue(report, Object.class)))
            .metadata(Map.of("model_calls", report.cost().modelCalls(), "cost_usd", report.cost().usd(),
                    "list_cost_usd", report.cost().listUsd()))
            .build();
    }
}
