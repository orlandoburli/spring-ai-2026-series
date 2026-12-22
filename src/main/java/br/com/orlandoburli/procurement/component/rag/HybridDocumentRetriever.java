package br.com.orlandoburli.procurement.component.rag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.config.RetrievalProperties;
import br.com.orlandoburli.procurement.dao.FullTextSearch;
import br.com.orlandoburli.procurement.model.rag.SearchFilters;

/**
 * Vector search and full-text search with the same filter, fused by rank. A question that
 * names a control number or an article also gets that document by its key, ahead of both.
 */
@Component
@Profile("!worker")
public class HybridDocumentRetriever implements DocumentRetriever {

    /** The score of a document fetched by its key; fused scores stay far below it. */
    public static final double EXACT = 1.0;

    private static final int RRF_K = 60;

    private final VectorStore vectorStore;
    private final FullTextSearch fullText;
    private final int candidates;

    public HybridDocumentRetriever(VectorStore vectorStore, FullTextSearch fullText, RetrievalProperties properties) {
        this.vectorStore = vectorStore;
        this.fullText = fullText;
        this.candidates = properties.candidates();
    }

    @Override
    public List<Document> retrieve(Query query) {
        Filter.@Nullable Expression filter =
                (Filter.Expression) query.context().get(VectorStoreDocumentRetriever.FILTER_EXPRESSION);
        List<Document> semantic = vectorStore.similaritySearch(SearchRequest.builder()
            .query(query.text())
            .topK(candidates)
            .filterExpression(filter)
            .build());
        List<Document> lexical = fullText.search(query.text(), filter, candidates);

        Map<String, Document> documents = new LinkedHashMap<>();
        for (Document document : exact(query)) {
            documents.put(document.getId(), document.mutate().score(EXACT).build());
        }
        for (Document document : Rrf.fuse(List.of(semantic, lexical), RRF_K, candidates)) {
            documents.putIfAbsent(document.getId(), document);
        }
        return new ArrayList<>(documents.values());
    }

    private List<Document> exact(Query query) {
        List<Document> found = new ArrayList<>();
        for (String number : References.controlNumbers(query.text())) {
            // Digits, dashes and a slash only, so it is safe inside the path.
            found.addAll(fullText.lookup("$.controlNumber == \"%s\"".formatted(number), 1));
        }
        String norm = query.context().get(FilterExtractor.SEARCH_FILTERS) instanceof SearchFilters filters
                ? filters.norm() : null;
        for (var article : References.articles(query.text())) {
            String suffix = article.suffix() == null
                    ? "!exists($.suffix)" : "$.suffix == \"%s\"".formatted(article.suffix());
            String path = "$.article == %d && %s".formatted(article.number(), suffix);
            if (norm != null) {
                path += " && $.norm == \"%s\"".formatted(norm);
            }
            found.addAll(fullText.lookup(path, candidates));
        }
        return found;
    }
}
