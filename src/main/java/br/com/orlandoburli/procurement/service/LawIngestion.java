package br.com.orlandoburli.procurement.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import br.com.orlandoburli.procurement.component.ingest.ArticleSplitter;
import br.com.orlandoburli.procurement.component.ingest.DocumentStore;
import br.com.orlandoburli.procurement.component.ingest.FileHashes;
import br.com.orlandoburli.procurement.component.ingest.LawReader;
import br.com.orlandoburli.procurement.config.IngestProperties;

/** The law, one document per article. */
@Service
@Profile("ingest")
public class LawIngestion {

    private static final Log log = LogFactory.getLog(LawIngestion.class);

    private final LawReader law;
    private final ArticleSplitter articles;
    private final DocumentStore store;
    private final IngestProperties props;

    public LawIngestion(LawReader law, ArticleSplitter articles, DocumentStore store, IngestProperties props) {
        this.law = law;
        this.articles = articles;
        this.store = store;
        this.props = props;
    }

    public void ingest() throws IOException {
        store.prepare();
        Path page = props.dataDir().resolve("law/l14133.htm");
        if (!Files.isRegularFile(page)) {
            log.warn("No law page at " + page + ": run make law");
            return;
        }
        store.store(page, FileHashes.sha256(page), file -> articles.apply(List.of(law.read(file))), () -> { });
    }
}
