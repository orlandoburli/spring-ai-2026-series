package br.com.orlandoburli.procurement.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.a2aproject.sdk.client.http.A2ACardResolver;
import org.a2aproject.sdk.client.transport.spi.interceptors.ClientCallContext;
import org.a2aproject.sdk.spec.Artifact;
import org.a2aproject.sdk.spec.DataPart;
import org.a2aproject.sdk.spec.Part;
import org.springframework.ai.agent.a2a.client.A2ARemoteAgent;
import org.springframework.context.annotation.Profile;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

import br.com.orlandoburli.procurement.component.tracing.TraceHeaders;
import br.com.orlandoburli.procurement.config.WatcherProperties;
import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.watcher.WatcherReport;

/** One review, as an A2A task. The card is read each time, so the watcher may move. */
@Component
@Profile("!worker")
public class WatcherClient {

    private final WatcherProperties watcher;
    private final WatcherToken token;
    private final JsonMapper json;
    private final TraceHeaders trace;

    public WatcherClient(WatcherProperties watcher, WatcherToken token, JsonMapper json, TraceHeaders trace) {
        this.watcher = watcher;
        this.token = token;
        this.json = json;
        this.trace = trace;
    }

    public WatcherReport review(AgencyPeriod period) {
        var card = A2ACardResolver.builder().baseUrl(watcher.url()).build().getAgentCard();
        var headers = new HashMap<>(trace.current());
        var remote = A2ARemoteAgent.builder(card)
            .inputConverter(AgencyPeriod.class, (input, context) -> List.<Part<?>>of(part((AgencyPeriod) input)))
            .outputConverter(new ParameterizedTypeReference<WatcherReport>() {
            }, (artifacts, context) -> report(artifacts))
            .timeout(watcher.timeout())
            .callContext(context -> {
                headers.put("Authorization", "Bearer " + token.value());
                return new ClientCallContext(Map.of(), headers);
            })
            .build();
        return remote.result(period).output();
    }

    private static DataPart part(AgencyPeriod period) {
        return new DataPart(Map.of("agency", period.agencyCnpj(), "from", period.from().toString(), "to",
                period.to().toString()));
    }

    private WatcherReport report(List<Artifact> artifacts) {
        var data = (DataPart) artifacts.getFirst().parts().getFirst();
        return json.convertValue(data.data(), WatcherReport.class);
    }
}
