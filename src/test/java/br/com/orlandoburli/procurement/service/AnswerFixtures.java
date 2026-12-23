package br.com.orlandoburli.procurement.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import br.com.orlandoburli.procurement.config.ChatConfiguration;

/** Replies and a client that always finds art. 75. */
final class AnswerFixtures {

    static final String VALID = """
        {"text":"The tender can be waived in the cases of art. 75.",
         "citations":[{"document":"Brazilian Law 14.133/2021","reference":"art. 75"}],
         "confidence":"HIGH"}""";

    /** Matches the schema, but breaks a business rule: the text is blank. */
    static final String BLANK_TEXT = """
        {"text":" ","citations":[],"confidence":"LOW"}""";

    static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private AnswerFixtures() {
    }

    /** A ChatClient with the real retrieval advisor over a store that always finds art. 75. */
    static ChatClient client(ChatModel model) {
        Document art75 = Document.builder()
            .text("Art. 75. É dispensável a licitação:")
            .metadata(Map.of("source", "law-14133", "article", 75))
            .build();
        VectorStore store = mock(VectorStore.class);
        when(store.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(art75));
        return ChatClient.builder(model).defaultAdvisors(ChatConfiguration.retrieval(store)).build();
    }
}
