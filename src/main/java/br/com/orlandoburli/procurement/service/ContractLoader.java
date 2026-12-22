package br.com.orlandoburli.procurement.service;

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

import br.com.orlandoburli.procurement.component.ingest.ContractReader;
import br.com.orlandoburli.procurement.dao.ContractRows;
import br.com.orlandoburli.procurement.model.ingest.LoadResult;
import br.com.orlandoburli.procurement.model.ingest.PncpPage;

/**
 * Loads pages of PNCP contracts into the vector store and the {@code contrato} table, for
 * a download made while the app is running.
 */
@Component
@Profile("!worker")
public class ContractLoader {

    private final JsonMapper json;
    private final ContractRows rows;
    private final VectorStore vectorStore;
    private final JdbcClient db;

    public ContractLoader(JsonMapper json, ContractRows rows, VectorStore vectorStore, JdbcClient db) {
        this.json = json;
        this.rows = rows;
        this.vectorStore = vectorStore;
        this.db = db;
    }

    public LoadResult load(String pageBody) {
        PncpPage page = json.readValue(pageBody, PncpPage.class);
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
        return new LoadResult(page.data().size(), page.pagesLeft());
    }

    public void completed(String agencyCnpj, LocalDate from, LocalDate to) {
        rows.loaded(agencyCnpj, from, to);
    }
}
