package br.com.orlandoburli.procurement.component.rag;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.ai.document.Document;

/** Reciprocal rank fusion: merges ranked lists whose scores cannot be compared. */
public final class Rrf {

    private Rrf() {
    }

    /** Each document scores 1 / (k + rank) in every list it appears in; the sum is its new score. */
    public static List<Document> fuse(List<List<Document>> rankings, int k, int limit) {
        Map<String, Document> documents = new LinkedHashMap<>();
        Map<String, Double> scores = new LinkedHashMap<>();
        for (List<Document> ranking : rankings) {
            for (int i = 0; i < ranking.size(); i++) {
                Document document = ranking.get(i);
                documents.putIfAbsent(document.getId(), document);
                scores.merge(document.getId(), 1.0 / (k + i + 1), Double::sum);
            }
        }
        return scores.entrySet().stream()
            .sorted(Map.Entry.comparingByValue(Comparator.<Double>reverseOrder()))
            .limit(limit)
            .map(entry -> Objects.requireNonNull(documents.get(entry.getKey())).mutate().score(entry.getValue()).build())
            .toList();
    }
}
