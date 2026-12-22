package br.com.orlandoburli.procurement.config;

import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings for the PNCP contracts download worker.
 *
 * @param baseUrl       PNCP public consultation API
 * @param from          first publication date to download (inclusive)
 * @param to            last publication date to download (inclusive)
 * @param cnpjOrgao     optional filter: only contracts of this agency (14 digits)
 * @param pageSize      records per page; the API allows at most 500
 * @param outputDir     where the NDJSON files are written
 * @param maxAttempts   attempts per page before giving up
 * @param backoff       wait before the first retry; doubles on each attempt
 * @param pauseBetween  pause between pages, to be gentle with a public API
 */
@ConfigurationProperties("pncp")
public record PncpProperties(
        String baseUrl,
        @Nullable LocalDate from,
        @Nullable LocalDate to,
        @Nullable String agencyCnpj,
        int pageSize,
        Path outputDir,
        int maxAttempts,
        Duration backoff,
        Duration pauseBetween) {
}
