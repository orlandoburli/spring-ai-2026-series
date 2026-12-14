package br.com.orlandoburli.procurement.tools;

import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import jakarta.annotation.PreDestroy;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.ingest.ContractLoader;
import br.com.orlandoburli.procurement.pncp.PncpClient;

/**
 * Downloads and ingests one agency's contracts, one job at a time. Jobs live in memory: a
 * restart loses them, and asking again downloads only what is missing from the index.
 */
@Component
@Profile("!worker")
class RefreshJobs {

    private static final Log log = LogFactory.getLog(RefreshJobs.class);

    private final PncpClient pncp;
    private final ContractLoader loader;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(Thread.ofVirtual().factory());

    RefreshJobs(PncpClient pncp, ContractLoader loader) {
        this.pncp = pncp;
        this.loader = loader;
    }

    String schedule(String cnpj, LocalDate de, LocalDate ate) {
        String jobId = UUID.randomUUID().toString().substring(0, 8);
        executor.execute(() -> run(jobId, cnpj, de, ate));
        return jobId;
    }

    private void run(String jobId, String cnpj, LocalDate de, LocalDate ate) {
        String job = "refresh " + jobId + " (" + cnpj + ", " + de + " to " + ate + ")";
        try {
            log.info(job + ": started");
            int contracts = 0;
            for (int page = 1; ; page++) {
                String body = pncp.contractsPage(de, ate, page, cnpj);
                if (body == null) {
                    break;
                }
                var loaded = loader.load(body);
                contracts += loaded.contracts();
                if (loaded.pagesLeft() <= 0 || loaded.contracts() == 0) {
                    break;
                }
            }
            loader.completed(cnpj, de, ate);
            log.info(job + ": " + contracts + " contracts loaded");
        }
        catch (RuntimeException e) {
            log.error(job + ": failed", e);
        }
    }

    @PreDestroy
    void stop() {
        executor.shutdownNow();
    }
}
