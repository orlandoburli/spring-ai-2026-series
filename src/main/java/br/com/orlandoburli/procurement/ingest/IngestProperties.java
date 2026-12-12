package br.com.orlandoburli.procurement.ingest;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Where the worker's contracts and the law page are: {@code ingest.data-dir}. */
@ConfigurationProperties("ingest")
record IngestProperties(Path dataDir) {
}
