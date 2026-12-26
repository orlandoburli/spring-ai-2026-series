package br.com.orlandoburli.watcher.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Where the assistant's tools are, where this agent is reached, and what the daily run
 * reviews.
 */
@ConfigurationProperties("watcher")
public record WatcherProperties(@DefaultValue("http://localhost:8080") String assistantUrl,
        @DefaultValue("http://localhost:8090") String publicUrl,
        @DefaultValue("http://localhost:9000") String authServerUrl, @DefaultValue List<String> sweepAgencies,
        @DefaultValue("30") int windowDays) {
}
