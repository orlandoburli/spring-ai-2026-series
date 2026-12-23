package br.com.orlandoburli.procurement.job;

import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import jakarta.annotation.PreDestroy;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.tool.RefreshState;
import br.com.orlandoburli.procurement.model.tool.RefreshStatus;
import br.com.orlandoburli.procurement.client.PncpClient;
import br.com.orlandoburli.procurement.service.ContractLoader;

/**
 * Downloads and ingests one agency's contracts, one job at a time. Jobs live in memory: a
 * restart loses them, and asking again downloads only what is missing from the index.
 */
@Component
@Profile("!worker")
public class RefreshJobs {

    private static final Log log = LogFactory.getLog(RefreshJobs.class);

    private final PncpClient pncp;
    private final ContractLoader loader;
    private final RefreshBoard board;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(Thread.ofVirtual().factory());

    public RefreshJobs(PncpClient pncp, ContractLoader loader, RefreshBoard board) {
        this.pncp = pncp;
        this.loader = loader;
        this.board = board;
    }

    public String schedule(String cnpj, LocalDate from, LocalDate to) {
        String jobId = UUID.randomUUID().toString().substring(0, 8);
        board.queued(new RefreshStatus(jobId, cnpj, from, to, RefreshState.QUEUED, null));
        executor.execute(() -> run(jobId, cnpj, from, to));
        return jobId;
    }

    private void run(String jobId, String cnpj, LocalDate from, LocalDate to) {
        String job = "refresh " + jobId + " (" + cnpj + ", " + from + " to " + to + ")";
        try {
            log.info(job + ": started");
            board.update(jobId, RefreshState.RUNNING, null);
            int contracts = 0;
            for (int page = 1; ; page++) {
                String body = pncp.contractsPage(from, to, page, cnpj);
                if (body == null) {
                    break;
                }
                var loaded = loader.load(body);
                contracts += loaded.contracts();
                if (loaded.pagesLeft() <= 0 || loaded.contracts() == 0) {
                    break;
                }
            }
            loader.completed(cnpj, from, to);
            board.update(jobId, RefreshState.DONE, contracts);
            log.info(job + ": " + contracts + " contracts loaded");
        }
        catch (RuntimeException e) {
            board.update(jobId, RefreshState.FAILED, null);
            log.error(job + ": failed", e);
        }
    }

    @PreDestroy
    public void stop() {
        executor.shutdownNow();
    }
}
