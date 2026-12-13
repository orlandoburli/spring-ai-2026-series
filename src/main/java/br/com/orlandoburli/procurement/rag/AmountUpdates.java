package br.com.orlandoburli.procurement.rag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.postretrieval.document.DocumentPostProcessor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * An article and the new values of its amounts travel together: the article alone would give
 * last year's amount, and a row alone does not say what the amount is for.
 */
@Component
@Profile("!worker")
class AmountUpdates implements DocumentPostProcessor {

    private static final String LAW = "lei-14133";

    private final FullTextSearch search;

    AmountUpdates(FullTextSearch search) {
        this.search = search;
    }

    @Override
    public List<Document> process(Query query, List<Document> documents) {
        Map<String, Document> result = new LinkedHashMap<>();
        documents.forEach(document -> result.put(document.getId(), document));
        for (Document document : new ArrayList<>(documents)) {
            var metadata = document.getMetadata();
            if (LAW.equals(metadata.get("norma")) && metadata.get("artigo") instanceof Number article) {
                add(result, "$.artigoAlvo == %d && %s".formatted(article.intValue(),
                        suffix("sufixoAlvo", metadata.get("sufixo"))));
            }
            else if (metadata.get("artigoAlvo") instanceof Number article) {
                add(result, "$.norma == \"%s\" && $.artigo == %d && %s".formatted(LAW, article.intValue(),
                        suffix("sufixo", metadata.get("sufixoAlvo"))));
            }
        }
        return List.copyOf(result.values());
    }

    private void add(Map<String, Document> result, String path) {
        search.lookup(path, 10).forEach(found -> result.putIfAbsent(found.getId(), found));
    }

    private static String suffix(String key, @Nullable Object value) {
        return value instanceof String suffix && suffix.matches("[A-Z]")
                ? "$.%s == \"%s\"".formatted(key, suffix) : "!exists($.%s)".formatted(key);
    }
}
