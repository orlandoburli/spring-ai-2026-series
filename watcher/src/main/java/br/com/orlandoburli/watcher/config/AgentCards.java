package br.com.orlandoburli.watcher.config;

import java.util.List;
import java.util.Map;

import org.a2aproject.sdk.spec.AgentCapabilities;
import org.a2aproject.sdk.spec.AgentCard;
import org.a2aproject.sdk.spec.AgentInterface;
import org.a2aproject.sdk.spec.AgentSkill;
import org.a2aproject.sdk.spec.ClientCredentialsOAuthFlow;
import org.a2aproject.sdk.spec.OAuth2SecurityScheme;
import org.a2aproject.sdk.spec.OAuthFlows;
import org.a2aproject.sdk.spec.SecurityRequirement;

/** What another agent reads before it calls this one. */
final class AgentCards {

    private AgentCards() {
    }

    static AgentCard of(WatcherProperties properties) {
        var token = new ClientCredentialsOAuthFlow(null,
                Map.of(SecurityConfiguration.SCOPE, "Ask for a contract review"),
                properties.authServerUrl() + "/oauth2/token");
        return AgentCard.builder()
            .name("contract-watcher")
            .description("Reviews the contracts a Brazilian public agency signed and describes what stands out")
            .version("1.0.0")
            .capabilities(AgentCapabilities.builder().streaming(false).pushNotifications(false).build())
            .defaultInputModes(List.of("application/json"))
            .defaultOutputModes(List.of("application/json"))
            .skills(List.of(AgentSkill.builder()
                .id("review-contracts")
                .name("Review contracts")
                .description("Input: agency (name or CNPJ) and optional from/to dates. Output: findings with "
                        + "contract ids, and what the review cost.")
                .tags(List.of("procurement", "contracts"))
                .build()))
            .supportedInterfaces(List.of(new AgentInterface("JSONRPC", properties.publicUrl() + "/", null, "1.0")))
            .securitySchemes(Map.of("oauth",
                    new OAuth2SecurityScheme(new OAuthFlows(null, token, null), "OAuth 2 client credentials", null)))
            .securityRequirements(
                    List.of(new SecurityRequirement(Map.of("oauth", List.of(SecurityConfiguration.SCOPE)))))
            .build();
    }
}
