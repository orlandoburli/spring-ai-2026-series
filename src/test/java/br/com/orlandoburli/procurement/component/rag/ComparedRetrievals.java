package br.com.orlandoburli.procurement.component.rag;

import java.util.List;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;

import br.com.orlandoburli.procurement.config.QueryStages;

/** The retrieval of an advisor, without the model's answer. */
final class ComparedRetrievals {

    private ComparedRetrievals() {
    }

    @SuppressWarnings("unchecked")
    static ComparedRetrieval of(RetrievalAugmentationAdvisor.Builder builder) {
        RetrievalAugmentationAdvisor advisor = builder.queryAugmenter(QueryStages.augmenter()).build();
        return question -> {
            ChatClientRequest request = ChatClientRequest.builder().prompt(new Prompt(question)).build();
            return (List<Document>) advisor.before(request, null).context()
                .get(RetrievalAugmentationAdvisor.DOCUMENT_CONTEXT);
        };
    }
}
