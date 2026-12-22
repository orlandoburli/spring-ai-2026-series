package br.com.orlandoburli.procurement.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import br.com.orlandoburli.procurement.component.ingest.ContractReader;
import br.com.orlandoburli.procurement.component.ingest.DocumentStore;
import br.com.orlandoburli.procurement.component.ingest.FileHashes;
import br.com.orlandoburli.procurement.config.IngestProperties;
import br.com.orlandoburli.procurement.dao.ContractRows;
import br.com.orlandoburli.procurement.model.ingest.PncpContract;

/** The contract files: a row for the tools and a document for the search. */
@Service
@Profile("ingest")
public class ContractIngestion {

    private static final Log log = LogFactory.getLog(ContractIngestion.class);

    private final ContractReader contracts;
    private final ContractRows rows;
    private final DocumentStore store;
    private final IngestProperties props;

    public ContractIngestion(ContractReader contracts, ContractRows rows, DocumentStore store,
            IngestProperties props) {
        this.contracts = contracts;
        this.rows = rows;
        this.store = store;
        this.props = props;
    }

    public void ingest() throws IOException {
        for (Path file : contractFiles()) {
            store.store(file, FileHashes.sha256(file), path -> {
                List<PncpContract> read = contracts.read(path);
                rows.upsert(read);
                return read.stream().map(ContractReader::toDocument).toList();
            }, () -> { });
            loaded(file);
        }
    }

    /** Writes the rows of the files already downloaded, without embedding anything. */
    public void backfill() throws IOException {
        for (Path file : contractFiles()) {
            List<PncpContract> read = contracts.read(file);
            rows.upsert(read);
            loaded(file);
            log.info("backfilled " + props.dataDir().relativize(file) + ": " + read.size() + " rows");
        }
    }

    private List<Path> contractFiles() throws IOException {
        Path contractsDir = props.dataDir().resolve("pncp/contracts");
        if (!Files.isDirectory(contractsDir)) {
            log.warn("No contracts in " + contractsDir + ": run make contracts");
            return List.of();
        }
        try (Stream<Path> list = Files.list(contractsDir)) {
            return list.filter(f -> f.toString().endsWith(".ndjson")).sorted().toList();
        }
    }

    /** The worker names each file after the publication day it holds. */
    private void loaded(Path file) {
        String name = String.valueOf(file.getFileName());
        if (name.matches("\\d{4}-\\d{2}-\\d{2}\\.ndjson")) {
            LocalDate day = LocalDate.parse(name.substring(0, 10));
            rows.loaded(null, day, day);
        }
    }
}
