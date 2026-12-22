package br.com.orlandoburli.procurement.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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

/** The contract files: one document per contract. */
@Service
@Profile("ingest")
public class ContractIngestion {

    private static final Log log = LogFactory.getLog(ContractIngestion.class);

    private final ContractReader contracts;
    private final DocumentStore store;
    private final IngestProperties props;

    public ContractIngestion(ContractReader contracts, DocumentStore store,
            IngestProperties props) {
        this.contracts = contracts;
        this.store = store;
        this.props = props;
    }

    public void ingest() throws IOException {
        for (Path file : contractFiles()) {
            store.store(file, FileHashes.sha256(file),
                    path -> contracts.read(path).stream().map(ContractReader::toDocument).toList(), () -> { });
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

}
