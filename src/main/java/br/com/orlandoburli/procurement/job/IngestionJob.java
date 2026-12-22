package br.com.orlandoburli.procurement.job;

import java.io.IOException;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.config.IngestProperties;
import br.com.orlandoburli.procurement.service.ContractIngestion;
import br.com.orlandoburli.procurement.service.LawIngestion;

/** Embeds the law and the worker's contract files into pgvector, then exits. */
@Component
@Profile("ingest")
public class IngestionJob implements ApplicationRunner {

    private final LawIngestion law;
    private final ContractIngestion contracts;
    private final IngestProperties props;

    public IngestionJob(LawIngestion law, ContractIngestion contracts, IngestProperties props) {
        this.law = law;
        this.contracts = contracts;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        // The law first: it is small, and a week of contracts takes a while.
        law.ingest();
        contracts.ingest();
    }
}
