package br.com.orlandoburli.procurement.job;

import br.com.orlandoburli.procurement.component.job.JobMetrics;
import java.io.IOException;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.config.IngestProperties;
import br.com.orlandoburli.procurement.service.ContractIngestion;
import br.com.orlandoburli.procurement.service.NormIngestion;

/** Embeds the norms and the worker's contract files into pgvector, then exits. */
@Component
@Profile("ingest")
public class IngestionJob implements ApplicationRunner {

    private final NormIngestion norms;
    private final ContractIngestion contracts;
    private final IngestProperties props;

    private final JobMetrics metrics;

    public IngestionJob(NormIngestion norms, ContractIngestion contracts, IngestProperties props,
            JobMetrics metrics) {
        this.metrics = metrics;
        this.norms = norms;
        this.contracts = contracts;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (props.backfillOnly()) {
            contracts.backfill();
            return;
        }
        // The norms first: they are small, and a week of contracts takes a while.
        metrics.articlesEmbedded(norms.ingest());
        contracts.ingest();
        metrics.succeeded("ingest");
    }
}
