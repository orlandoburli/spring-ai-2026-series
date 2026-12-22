package br.com.orlandoburli.procurement.component.answer;

import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.chat.model.ChatResponse;
import org.jspecify.annotations.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.chat.RetrievedSources;

/** The sources in the retrieved documents. */
@Component
public class DocumentSources {

    public RetrievedSources of(@Nullable ChatResponse response) {
        List<Document> retrieved = response == null ? null
            : response.getMetadata().get(RetrievalAugmentationAdvisor.DOCUMENT_CONTEXT);
        return of(retrieved == null ? List.of() : retrieved);
    }

    public RetrievedSources of(List<Document> documents) {
        Set<String> contracts = new HashSet<>();
        Map<String, Set<String>> norms = new HashMap<>();
        for (Document document : documents) {
            if (document.getMetadata().get("controlNumber") instanceof String number) {
                contracts.add(number);
            }
            else {
                addArticles(document, norms);
            }
        }
        return new RetrievedSources(contracts, norms);
    }

    private void addArticles(Document document, Map<String, Set<String>> norms) {
        var metadata = document.getMetadata();
        if (!(metadata.get("title") instanceof String title) || document.getText() == null) {
            return;
        }
        Matcher number = CitationPatterns.NORM_NUMBER.matcher(title);
        if (!number.find()) {
            return;
        }
        Set<String> articles = norms.computeIfAbsent(number.group(), key -> new HashSet<>());
        Matcher heading = CitationPatterns.HEADING.matcher(document.getText());
        while (heading.find()) {
            articles.add(heading.group(1).toUpperCase());
        }
        // A row of the values decree stands for the article of the law it updates.
        if (metadata.get("targetArticle") instanceof Number target) {
            String suffix = metadata.get("targetSuffix") instanceof String s ? "-" + s : "";
            articles.add(target.intValue() + suffix);
        }
    }
}
