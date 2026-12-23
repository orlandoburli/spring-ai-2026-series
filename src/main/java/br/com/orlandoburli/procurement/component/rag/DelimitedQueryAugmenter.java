package br.com.orlandoburli.procurement.component.rag;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;
import org.springframework.ai.rag.generation.augmentation.QueryAugmenter;

import br.com.orlandoburli.procurement.component.guard.PersonalDataRedactor;
import br.com.orlandoburli.procurement.model.guard.TokenMap;

/** Spring AI's contextual augmenter, with each document delimited and its CPFs tokenized. */
public class DelimitedQueryAugmenter implements QueryAugmenter {

    @Override
    public Query augment(Query query, List<Document> documents) {
        TokenMap tokens = query.context().get(TokenMap.KEY) instanceof TokenMap map ? map : new TokenMap();
        return ContextualQueryAugmenter.builder()
            // With an empty context the model still answers, and the system prompt makes it say so.
            .allowEmptyContext(true)
            .documentFormatter(list -> list.stream()
                .map(document -> DocumentDelimiter.wrap(document,
                        PersonalDataRedactor.tokenizeCpfs(String.valueOf(document.getText()), tokens)))
                .collect(Collectors.joining("\n\n")))
            .build()
            .augment(query, documents);
    }
}
