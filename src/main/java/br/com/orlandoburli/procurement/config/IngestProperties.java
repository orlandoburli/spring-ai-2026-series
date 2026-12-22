package br.com.orlandoburli.procurement.config;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where the worker's contracts and the norms are: {@code ingest.data-dir}. With
 * {@code ingest.backfill-only} the job only writes the contract rows.
 */
@ConfigurationProperties("ingest")
public record IngestProperties(Path dataDir, boolean backfillOnly) {
}
