package br.com.orlandoburli.procurement.ingest;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/**
 * Loads pages of PNCP contracts into the vector store and the {@code contrato} table, for
 * a download made while the app is running.
 */
@Component
@Profile("!worker")
public class ContractLoader {

    /** One page of GET /v1/contratos. */
    record Page(List<PncpContract> data, int paginasRestantes) {
    }

    /** How many pages are left after the one loaded. */
    public record Loaded(int contracts, int pagesLeft) {
    }

    private final JsonMapper json;
    private final ContractRows rows;
    private final VectorStore vectorStore;
    private final JdbcClient db;

    ContractLoader(JsonMapper json, ContractRows rows, VectorStore vectorStore, JdbcClient db) {
        this.json = json;
        this.rows = rows;
        this.vectorStore = vectorStore;
        this.db = db;
    }

    public Loaded load(String pageBody) {
        Page page = json.readValue(pageBody, Page.class);
        List<Document> documents = page.data().stream().map(ContractReader::toDocument).toList();
        if (!documents.isEmpty()) {
            // A contract already in the index is not embedded, and paid for, again.
            Set<String> indexed = db.sql("SELECT id::text FROM vector_store WHERE id IN (:ids)")
                .param("ids", documents.stream().map(d -> UUID.fromString(d.getId())).toList())
                .query(String.class)
                .list()
                .stream()
                .collect(Collectors.toSet());
            List<Document> missing = documents.stream().filter(d -> !indexed.contains(d.getId())).toList();
            if (!missing.isEmpty()) {
                vectorStore.add(missing);
            }
        }
        rows.upsert(page.data());
        return new Loaded(page.data().size(), page.paginasRestantes());
    }

    public void completed(String orgaoCnpj, LocalDate de, LocalDate ate) {
        rows.loaded(orgaoCnpj, de, ate);
    }
}
