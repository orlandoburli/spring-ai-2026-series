package br.com.orlandoburli.procurement.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** The contract watcher, another service, and the client this app uses to call it. */
@ConfigurationProperties("procurement.watcher")
public record WatcherProperties(@DefaultValue("http://localhost:8090") String url,
        @DefaultValue("90s") Duration timeout,
        @DefaultValue("http://localhost:9000/oauth2/token") String tokenUri,
        @DefaultValue("assistant") String clientId, @DefaultValue("") String clientSecret) {
}
