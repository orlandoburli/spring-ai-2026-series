package br.com.orlandoburli.procurement.ingest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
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
 * Embeds the norms and the worker's contract files into pgvector, then exits.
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
    private final ValuesTableReader valuesTable;
    private final NormsProperties norms;
    private final VectorStore vectorStore;
    private final JdbcClient db;
    private final IngestProperties props;
    private final ContractRows rows;

    IngestionJob(ContractReader contracts, LawReader law, ArticleSplitter articles, ValuesTableReader valuesTable,
            NormsProperties norms, VectorStore vectorStore, JdbcClient db, IngestProperties props,
            ContractRows rows) {
        this.rows = rows;
        this.contracts = contracts;
        this.law = law;
        this.articles = articles;
        this.valuesTable = valuesTable;
        this.norms = norms;
        this.vectorStore = vectorStore;
        this.db = db;
        this.props = props;
    }

    private interface Reading {
        List<Document> read(Path file) throws IOException;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (props.backfillOnly()) {
            backfill();
            return;
        }
        db.sql("""
            CREATE TABLE IF NOT EXISTS ingested_file (
                path        text PRIMARY KEY,
                sha256      text NOT NULL,
                documents   int  NOT NULL,
                ingested_at timestamptz NOT NULL DEFAULT now()
            )""").update();

        // The norms first: they are small, and a week of contracts takes a while.
        for (var norm : norms.items()) {
            ingest(norm);
        }
        removePart3Rows();
        addSignatureDay();

        for (Path file : contractFiles()) {
            ingest(file, sha256(file), path -> {
                List<PncpContract> read = contracts.read(path);
                rows.upsert(read);
                return read.stream().map(ContractReader::toDocument).toList();
            }, () -> { });
            loaded(file);
        }
    }

    /** Writes the rows of the files already downloaded, without embedding anything. */
    private void backfill() throws IOException {
        for (Path file : contractFiles()) {
            List<PncpContract> read = contracts.read(file);
            rows.upsert(read);
            loaded(file);
            log.info("backfilled " + props.dataDir().relativize(file) + ": " + read.size() + " rows");
        }
    }

    private List<Path> contractFiles() throws IOException {
        Path contractsDir = props.dataDir().resolve("pncp/contratos");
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

    private void ingest(NormsProperties.Norm norm) throws IOException {
        Path file = props.dataDir().resolve(norm.file());
        if (!Files.isRegularFile(file)) {
            log.warn("No " + norm.title() + " at " + file + ": run make law");
            return;
        }
        // The settings count too: a new title or article range changes the documents.
        String fingerprint = sha256(file) + ":" + Integer.toHexString(
                (norm.title() + norm.type() + norm.articles() + norm.valuesTable()).hashCode());
        Reading reading = norm.valuesTable()
            ? pdf -> valuesTable.read(pdf, norm, norms.require("lei-14133"))
            : html -> articles.split(law.read(html, norm), norm);
        // A norm is replaced whole, so an article that left the file leaves the index.
        ingest(file, fingerprint, reading,
                () -> db.sql("DELETE FROM vector_store WHERE metadata->>'norma' = ?").param(norm.id()).update());
    }

    private void ingest(Path file, String fingerprint, Reading reading, Runnable beforeStoring) throws IOException {
        String path = props.dataDir().relativize(file).toString();
        boolean seen = db.sql("SELECT count(*) FROM ingested_file WHERE path = ? AND sha256 = ?")
            .params(path, fingerprint)
            .query(Integer.class)
            .single() > 0;
        if (seen) {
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
        db.sql("""
            INSERT INTO ingested_file (path, sha256, documents) VALUES (?, ?, ?)
            ON CONFLICT (path) DO UPDATE
            SET sha256 = excluded.sha256, documents = excluded.documents, ingested_at = now()""")
            .params(path, fingerprint, documents.size())
            .update();
        log.info("ingested " + path + ": " + documents.size() + " documents");
    }

    /** Part 3 stored the law under source=lei-14133; drop those rows once the new ones are in. */
    private void removePart3Rows() {
        boolean replaced = db.sql("SELECT count(*) FROM vector_store WHERE metadata->>'norma' = 'lei-14133'")
            .query(Integer.class)
            .single() > 0;
        if (replaced) {
            db.sql("DELETE FROM vector_store WHERE metadata->>'source' = 'lei-14133'").update();
            db.sql("DELETE FROM ingested_file WHERE path = 'lei/l14133.htm'").update();
        }
    }

    /**
     * Contracts ingested by part 3 have the signature date only as text. The day number is
     * derived from it in place, which costs no embedding calls.
     */
    private void addSignatureDay() {
        int updated = db.sql("""
            UPDATE vector_store
            SET metadata = (metadata::jsonb || jsonb_build_object('dataAssinaturaDia',
                    (metadata->>'dataAssinatura')::date - DATE '1970-01-01'))::json
            WHERE metadata->>'source' = 'pncp'
              AND metadata->>'dataAssinatura' IS NOT NULL
              AND metadata->>'dataAssinaturaDia' IS NULL""").update();
        if (updated > 0) {
            log.info("added dataAssinaturaDia to " + updated + " contracts");
        }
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
