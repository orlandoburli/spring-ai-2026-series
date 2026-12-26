package br.com.orlandoburli.watcher.config;

import org.a2aproject.sdk.jsonrpc.common.json.JsonProcessingException;
import org.a2aproject.sdk.jsonrpc.common.json.JsonUtil;
import org.springframework.ai.agent.a2a.server.autoconfigure.AdvertisedAgent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * Serves the card with the A2A SDK's own JSON mapping. Spring AI Agent 0.8.1 writes it with
 * Jackson, and a client cannot read the security requirements that way.
 */
@Configuration(proxyBeanMethods = false)
public class AgentCardRoute {

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    RouterFunction<ServerResponse> protocolCard(AdvertisedAgent agent) throws JsonProcessingException {
        String card = JsonUtil.toJson(agent.agentCard());
        return RouterFunctions.route()
            .GET("/.well-known/agent-card.json",
                    request -> ServerResponse.ok().contentType(MediaType.APPLICATION_JSON).body(card))
            .build();
    }
}
