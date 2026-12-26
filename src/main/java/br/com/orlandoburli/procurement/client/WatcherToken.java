package br.com.orlandoburli.procurement.client;

import java.util.Objects;

import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.config.WatcherProperties;

/** This app's own token for the watcher: client credentials, kept until it expires. */
@Component
@Profile("!worker")
public class WatcherToken {

    private static final String ID = "watcher";

    private final AuthorizedClientServiceOAuth2AuthorizedClientManager manager;

    public WatcherToken(WatcherProperties watcher) {
        var clients = new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId(ID)
            .clientId(watcher.clientId())
            .clientSecret(watcher.clientSecret())
            .tokenUri(watcher.tokenUri())
            .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
            .scope("watcher.review")
            .build());
        this.manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(clients,
                new InMemoryOAuth2AuthorizedClientService(clients));
        manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder().clientCredentials().build());
    }

    public String value() {
        var client = manager
            .authorize(OAuth2AuthorizeRequest.withClientRegistrationId(ID).principal("procurement-assistant").build());
        return Objects.requireNonNull(client, "no token for the watcher").getAccessToken().getTokenValue();
    }
}
