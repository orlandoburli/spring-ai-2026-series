package br.com.orlandoburli.procurement.component.rag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.postretrieval.document.DocumentPostProcessor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.dao.FullTextSearch;

/**
 * An article and the new values of its amounts travel together: the article alone would give
 * last year's amount, and a row alone does not say what the amount is for.
 */
@Component
@Profile("!worker")
public class AmountUpdates implements DocumentPostProcessor {

    private static final String LAW = "law-14133";

    private final FullTextSearch search;

    public AmountUpdates(FullTextSearch search) {
        this.search = search;
    }

    @Override
    public List<Document> process(Query query, List<Document> documents) {
        Map<String, Document> result = new LinkedHashMap<>();
        documents.forEach(document -> result.put(document.getId(), document));
        for (Document document : new ArrayList<>(documents)) {
            var metadata = document.getMetadata();
            if (LAW.equals(metadata.get("norm")) && metadata.get("article") instanceof Number article) {
                add(result, "$.targetArticle == %d && %s".formatted(article.intValue(),
                        suffix("targetSuffix", metadata.get("suffix"))));
            }
            else if (metadata.get("targetArticle") instanceof Number article) {
                add(result, "$.norm == \"%s\" && $.article == %d && %s".formatted(LAW, article.intValue(),
                        suffix("suffix", metadata.get("targetSuffix"))));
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
