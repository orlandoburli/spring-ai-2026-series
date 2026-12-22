package br.com.orlandoburli.procurement.service;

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
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import br.com.orlandoburli.procurement.client.PncpClient;
import br.com.orlandoburli.procurement.config.PncpProperties;

/**
 * Writes one NDJSON file per publication day, one contract per line. A day that already has
 * a file is skipped, so an interrupted run can be restarted with the same dates.
 */
@Service
@Profile("worker")
public class DayDownloader {

    private static final Log log = LogFactory.getLog(DayDownloader.class);

    private final PncpClient client;
    private final PncpProperties props;
    private final ObjectMapper json;

    public DayDownloader(PncpClient client, PncpProperties props, ObjectMapper json) {
        this.client = client;
        this.props = props;
        this.json = json;
    }

    /** The number of contracts written. */
    public long download(LocalDate day, Path dir) {
        Path target = dir.resolve(day + ".ndjson");
        if (Files.exists(target)) {
            log.info("%s: already downloaded, skipping".formatted(day));
            return 0;
        }
        Path partial = dir.resolve(day + ".ndjson.part");
        try {
            Files.createDirectories(dir);
            long count;
            try (BufferedWriter out = Files.newBufferedWriter(partial, StandardCharsets.UTF_8)) {
                count = writePages(day, out);
            }
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            log.info("%s: %d contracts".formatted(day, count));
            return count;
        }
        catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private long writePages(LocalDate day, BufferedWriter out) throws IOException {
        long count = 0;
        for (int page = 1; ; page++) {
            String body = client.contractsPage(day, page);
            if (body == null) {
                return count; // 204: no (more) contracts that day
            }
            JsonNode root = json.readTree(body);
            for (JsonNode contract : root.path("data")) {
                out.write(json.writeValueAsString(contract));
                out.newLine();
                count++;
            }
            if (root.path("paginasRestantes").asInt(0) <= 0 || root.path("data").isEmpty()) {
                return count;
            }
            PncpClient.sleep(props.pauseBetween());
        }
    }
}
