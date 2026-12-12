package br.com.orlandoburli.procurement.ingest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Embeds the worker's contract files and the law page into pgvector, then exits.
 * A file whose SHA-256 is already in {@code ingested_file} is skipped, so only new
 * or changed files cost embedding calls.
 */
@Component
@Profile("ingest")
class IngestionJob implements ApplicationRunner {

    private static final Log log = LogFactory.getLog(IngestionJob.class);
    private static final int SLICE = 1_000;

    private final ContractReader contracts;
    private final LawReader law;
    private final ArticleSplitter articles;
    private final VectorStore vectorStore;
    private final JdbcClient db;
    private final IngestProperties props;

    IngestionJob(ContractReader contracts, LawReader law, ArticleSplitter articles,
            VectorStore vectorStore, JdbcClient db, IngestProperties props) {
        this.contracts = contracts;
        this.law = law;
        this.articles = articles;
        this.vectorStore = vectorStore;
        this.db = db;
        this.props = props;
    }

    private interface Reading {
        List<Document> read(Path file) throws IOException;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        db.sql("""
            CREATE TABLE IF NOT EXISTS ingested_file (
                path        text PRIMARY KEY,
                sha256      text NOT NULL,
                documents   int  NOT NULL,
                ingested_at timestamptz NOT NULL DEFAULT now()
            )""").update();

        // The law first: it is small, and a week of contracts takes a while.
        Path lawPage = props.dataDir().resolve("lei/l14133.htm");
        if (Files.isRegularFile(lawPage)) {
            ingest(lawPage, file -> articles.apply(List.of(law.read(file))));
        }
        else {
            log.warn("No law page at " + lawPage + ": run make law");
        }

        Path contractsDir = props.dataDir().resolve("pncp/contratos");
        if (Files.isDirectory(contractsDir)) {
            List<Path> files;
            try (Stream<Path> list = Files.list(contractsDir)) {
                files = list.filter(f -> f.toString().endsWith(".ndjson")).sorted().toList();
            }
            for (Path file : files) {
                ingest(file, contracts::read);
            }
        }
        else {
            log.warn("No contracts in " + contractsDir + ": run make contracts");
        }
    }

    private void ingest(Path file, Reading reading) throws IOException {
        String path = props.dataDir().relativize(file).toString();
        String sha256 = sha256(file);
        boolean seen = db.sql("SELECT count(*) FROM ingested_file WHERE path = ? AND sha256 = ?")
            .params(path, sha256)
            .query(Integer.class)
            .single() > 0;
        if (seen) {
            log.info("skipped " + path + " (unchanged)");
            return;
        }

        List<Document> documents = reading.read(file);
        // In slices, so a large file shows progress.
        for (int from = 0; from < documents.size(); from += SLICE) {
            int to = Math.min(from + SLICE, documents.size());
            vectorStore.add(documents.subList(from, to));
            if (to < documents.size()) {
                log.info(path + ": " + to + " of " + documents.size() + " documents stored");
            }
        }
        // Recorded only after every document was stored: a failed file runs again.
        db.sql("""
            INSERT INTO ingested_file (path, sha256, documents) VALUES (?, ?, ?)
            ON CONFLICT (path) DO UPDATE
            SET sha256 = excluded.sha256, documents = excluded.documents, ingested_at = now()""")
            .params(path, sha256, documents.size())
            .update();
        log.info("ingested " + path + ": " + documents.size() + " documents");
    }

    private static String sha256(Path file) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
        }
        catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
