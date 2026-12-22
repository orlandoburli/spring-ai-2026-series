package br.com.orlandoburli.procurement.dao;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.pgvector.PgVectorFilterExpressionConverter;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The queries PgVectorStore does not have: words, and lookups by metadata. */
@Component
@Profile("!worker")
public class FullTextSearch {

    private final JdbcClient db;
    private final JsonMapper json;
    // The same converter PgVectorStore uses, so both searches see the same documents.
    private final PgVectorFilterExpressionConverter converter = new PgVectorFilterExpressionConverter();

    public FullTextSearch(JdbcClient db, JsonMapper json) {
        this.db = db;
        this.json = json;
    }

    /**
     * Documents with all the words first. A whole question rarely has them all in one
     * document, so the remaining places go to documents with any of them.
     */
    public List<Document> search(String text, Filter.@Nullable Expression filter, int limit) {
        List<Document> all = query(text, filter, limit);
        if (all.size() >= limit) {
            return all;
        }
        String anyWord = String.join(" or ", text.replace("\"", " ").strip().split("\\s+"));
        List<Document> any = query(anyWord, filter, limit);
        return java.util.stream.Stream.concat(all.stream(), any.stream()
                .filter(document -> all.stream().noneMatch(seen -> seen.getId().equals(document.getId()))))
            .limit(limit)
            .toList();
    }

    private List<Document> query(String text, Filter.@Nullable Expression filter, int limit) {
        // The whole condition, "metadata::jsonb @@ '...'::jsonpath", as PgVectorStore writes it.
        String condition = filter == null ? "" : "AND " + converter.convertExpression(filter);
        String sql = """
            SELECT id::text AS id, content, metadata::text AS metadata
            FROM vector_store, websearch_to_tsquery('portuguese', :text) AS query
            WHERE content_tsv @@ query %s
            ORDER BY ts_rank(content_tsv, query) DESC, id
            LIMIT :limit""".formatted(condition);
        return db.sql(sql)
            .param("text", text)
            .param("limit", limit)
            .query((row, n) -> document(row.getString("id"), row.getString("content"), row.getString("metadata")))
            .list();
    }

    /** Documents whose metadata matches a jsonpath condition. */
    public List<Document> lookup(String path, int limit) {
        return db.sql("""
                SELECT id::text AS id, content, metadata::text AS metadata
                FROM vector_store
                WHERE metadata::jsonb @@ CAST(:path AS jsonpath)
                ORDER BY metadata->>'norm', content
                LIMIT :limit""")
            .param("path", path)
            .param("limit", limit)
            .query((row, n) -> document(row.getString("id"), row.getString("content"), row.getString("metadata")))
            .list();
    }

    private Document document(String id, String content, String metadata) {
        return Document.builder()
            .id(id)
            .text(content)
            .metadata(json.readValue(metadata, new TypeReference<Map<String, Object>>() {
            }))
            .build();
    }
}
