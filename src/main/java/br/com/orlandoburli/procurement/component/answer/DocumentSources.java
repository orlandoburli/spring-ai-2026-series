package br.com.orlandoburli.procurement.component.answer;

import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.jspecify.annotations.Nullable;
import java.util.HashSet;
import java.util.List;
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
            : response.getMetadata().get(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS);
        return of(retrieved == null ? List.of() : retrieved);
    }

    public RetrievedSources of(List<Document> documents) {
        Set<String> contracts = new HashSet<>();
        Set<String> articles = new HashSet<>();
        for (Document document : documents) {
            if (document.getMetadata().get("controlNumber") instanceof String number) {
                contracts.add(number);
            }
            else if ("law-14133".equals(document.getMetadata().get("source")) && document.getText() != null) {
                Matcher heading = CitationPatterns.HEADING.matcher(document.getText());
                while (heading.find()) {
                    articles.add(heading.group(1).toUpperCase());
                }
            }
        }
        return new RetrievedSources(contracts, articles);
    }
}
