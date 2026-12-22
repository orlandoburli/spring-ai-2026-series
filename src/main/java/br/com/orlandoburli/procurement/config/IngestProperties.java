package br.com.orlandoburli.procurement.config;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Where the worker's contracts and the norms are: {@code ingest.data-dir}. */
@ConfigurationProperties("ingest")
public record IngestProperties(Path dataDir) {
}
