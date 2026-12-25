package br.com.orlandoburli.procurement.job;

import java.nio.file.Files;
import br.com.orlandoburli.procurement.component.job.JobMetrics;
import java.nio.file.Path;
import java.time.LocalDate;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.config.PncpProperties;
import br.com.orlandoburli.procurement.service.DayDownloader;

/**
 * Downloads contracts published on PNCP between {@code pncp.from} and {@code pncp.to}.
 * Runs only with the {@code worker} profile, then the application exits.
 */
@Component
@Profile("worker")
public class ContractDownloadWorker implements ApplicationRunner {

    private static final Log log = LogFactory.getLog(ContractDownloadWorker.class);

    private final DayDownloader downloader;
    private final PncpProperties props;

    private final JobMetrics metrics;

    public ContractDownloadWorker(DayDownloader downloader, PncpProperties props, JobMetrics metrics) {
        this.metrics = metrics;
        this.downloader = downloader;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        LocalDate to = props.to() != null ? props.to() : LocalDate.now().minusDays(1);
        LocalDate from = props.from() != null ? props.from() : to.minusDays(6);
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("pncp.from (%s) is after pncp.to (%s)".formatted(from, to));
        }

        Path dir = props.outputDir().resolve("contracts");
        log.info("Downloading PNCP contracts published from %s to %s into %s%s".formatted(
                from, to, dir.toAbsolutePath(),
                props.agencyCnpj() != null && !props.agencyCnpj().isBlank()
                        ? " (agency " + props.agencyCnpj() + ")" : ""));

        long total = 0;
        long skipped = from.datesUntil(to.plusDays(1))
            .filter(day -> Files.exists(dir.resolve(day + ".ndjson")))
            .count();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            total += downloader.download(day, dir);
        }
        log.info("Done: %d contracts written".formatted(total));
        metrics.contractsFetched(total);
        // A day that already has a file counts as zero, so only a first download is checked.
        if (skipped == 0) {
            metrics.requireContracts(total, from, to);
        }
        metrics.succeeded("contracts");
    }
}
