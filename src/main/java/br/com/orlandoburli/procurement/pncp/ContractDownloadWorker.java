package br.com.orlandoburli.procurement.pncp;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Downloads contracts published on PNCP between {@code pncp.from} and {@code pncp.to}.
 *
 * <p>Writes one NDJSON file per publication day (one contract per line) to
 * {@code pncp.output-dir}/contratos/YYYY-MM-DD.ndjson. Days that already have a file are
 * skipped, so an interrupted run can be restarted with the same dates.
 *
 * <p>Runs only with the {@code worker} profile, then the application exits.
 */
@Component
@Profile("worker")
class ContractDownloadWorker implements ApplicationRunner {

    private static final Log log = LogFactory.getLog(ContractDownloadWorker.class);

    private final PncpClient client;
    private final PncpProperties props;
    private final ObjectMapper json;

    ContractDownloadWorker(PncpClient client, PncpProperties props, ObjectMapper json) {
        this.client = client;
        this.props = props;
        this.json = json;
    }

    @Override
    public void run(ApplicationArguments args) {
        LocalDate to = props.to() != null ? props.to() : LocalDate.now().minusDays(1);
        LocalDate from = props.from() != null ? props.from() : to.minusDays(6);
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("pncp.from (%s) is after pncp.to (%s)".formatted(from, to));
        }

        Path dir = props.outputDir().resolve("contratos");
        createDirectories(dir);
        log.info("Downloading PNCP contracts published from %s to %s into %s%s".formatted(
                from, to, dir.toAbsolutePath(),
                props.cnpjOrgao() != null && !props.cnpjOrgao().isBlank()
                        ? " (agency " + props.cnpjOrgao() + ")" : ""));

        long total = 0;
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            total += downloadDay(day, dir);
        }
        log.info("Done: %d contracts written".formatted(total));
    }

    private long downloadDay(LocalDate day, Path dir) {
        Path target = dir.resolve(day + ".ndjson");
        if (Files.exists(target)) {
            log.info("%s: already downloaded, skipping".formatted(day));
            return 0;
        }

        Path partial = dir.resolve(day + ".ndjson.part");
        long count = 0;
        try (BufferedWriter out = Files.newBufferedWriter(partial, StandardCharsets.UTF_8)) {
            int page = 1;
            while (true) {
                String body = client.contractsPage(day, page);
                if (body == null) {
                    break; // 204: no (more) contracts that day
                }
                JsonNode root = json.readTree(body);
                for (JsonNode contract : root.path("data")) {
                    out.write(json.writeValueAsString(contract));
                    out.newLine();
                    count++;
                }
                int remaining = root.path("paginasRestantes").asInt(0);
                if (remaining <= 0 || root.path("data").isEmpty()) {
                    break;
                }
                page++;
                PncpClient.sleep(props.pauseBetween());
            }
        }
        catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }

        move(partial, target);
        log.info("%s: %d contracts".formatted(day, count));
        return count;
    }

    private static void createDirectories(Path dir) {
        try {
            Files.createDirectories(dir);
        }
        catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static void move(Path from, Path to) {
        try {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        }
        catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
