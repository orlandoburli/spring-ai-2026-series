package br.com.orlandoburli.procurement.component.ingest;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.config.IngestProperties;
import br.com.orlandoburli.procurement.dao.IngestedFileDao;
import br.com.orlandoburli.procurement.model.ingest.DocumentReading;

/**
 * Embeds the documents of a file. A file whose fingerprint is already recorded is skipped,
 * so only new or changed files cost embedding calls.
 */
@Component
@Profile("ingest")
public class DocumentStore {

    private static final Log log = LogFactory.getLog(DocumentStore.class);
    private static final int SLICE = 1_000;

    private final VectorStore vectorStore;
    private final IngestedFileDao files;
    private final IngestProperties props;

    public DocumentStore(VectorStore vectorStore, IngestedFileDao files, IngestProperties props) {
        this.vectorStore = vectorStore;
        this.files = files;
        this.props = props;
    }

    public void prepare() {
        files.createTable();
    }

    public void store(Path file, String fingerprint, DocumentReading reading, Runnable beforeStoring)
            throws IOException {
        String path = props.dataDir().relativize(file).toString();
        if (files.isIngested(path, fingerprint)) {
            log.info("skipped " + path + " (unchanged)");
            return;
        }
        List<Document> documents = reading.read(file);
        beforeStoring.run();
        // In slices, so a large file shows progress.
        for (int from = 0; from < documents.size(); from += SLICE) {
            int to = Math.min(from + SLICE, documents.size());
            vectorStore.add(documents.subList(from, to));
            if (to < documents.size()) {
                log.info(path + ": " + to + " of " + documents.size() + " documents stored");
            }
        }
        // Recorded only after every document was stored: a failed file runs again.
        files.record(path, fingerprint, documents.size());
        log.info("ingested " + path + ": " + documents.size() + " documents");
    }
}
