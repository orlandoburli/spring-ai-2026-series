package br.com.orlandoburli.procurement.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import br.com.orlandoburli.procurement.component.ingest.ArticleSplitter;
import br.com.orlandoburli.procurement.component.ingest.DocumentStore;
import br.com.orlandoburli.procurement.component.ingest.FileHashes;
import br.com.orlandoburli.procurement.component.ingest.LawReader;
import br.com.orlandoburli.procurement.component.ingest.ValuesTableReader;
import br.com.orlandoburli.procurement.config.IngestProperties;
import br.com.orlandoburli.procurement.config.NormsProperties;
import br.com.orlandoburli.procurement.dao.VectorStoreDao;
import br.com.orlandoburli.procurement.model.ingest.DocumentReading;
import br.com.orlandoburli.procurement.model.ingest.Norm;

/** The norms, one document per article or per row of the values decree. */
@Service
@Profile("ingest")
public class NormIngestion {

    private static final Log log = LogFactory.getLog(NormIngestion.class);

    private final NormsProperties norms;
    private final LawReader law;
    private final ArticleSplitter articles;
    private final ValuesTableReader valuesTable;
    private final DocumentStore store;
    private final VectorStoreDao vectors;
    private final IngestProperties props;

    public NormIngestion(NormsProperties norms, LawReader law, ArticleSplitter articles,
            ValuesTableReader valuesTable, DocumentStore store, VectorStoreDao vectors, IngestProperties props) {
        this.norms = norms;
        this.law = law;
        this.articles = articles;
        this.valuesTable = valuesTable;
        this.store = store;
        this.vectors = vectors;
        this.props = props;
    }

    /** The number of articles embedded again. */
    public int ingest() throws IOException {
        store.prepare();
        int embedded = 0;
        for (var norm : norms.items()) {
            embedded += ingest(norm);
        }
        vectors.removePart3Rows();
        vectors.addSignatureDay();
        return embedded;
    }

    private int ingest(Norm norm) throws IOException {
        Path file = props.dataDir().resolve(norm.file());
        if (!Files.isRegularFile(file)) {
            log.warn("No " + norm.title() + " at " + file + ": run make law");
            return 0;
        }
        // The settings count too: a new title or article range changes the documents.
        String fingerprint = FileHashes.sha256(file) + ":" + Integer.toHexString(
                (norm.title() + norm.type() + norm.articles() + norm.valuesTable()).hashCode());
        DocumentReading reading = norm.valuesTable()
            ? pdf -> valuesTable.read(pdf, norm, norms.require("law-14133"))
            : html -> articles.split(law.read(html, norm), norm);
        // A norm is replaced whole, so an article that left the file leaves the index.
        return store.store(file, fingerprint, reading, () -> vectors.deleteNorm(norm.id()));
    }
}
