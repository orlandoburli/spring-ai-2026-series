package br.com.orlandoburli.procurement.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionTurnAdvisor;

import br.com.orlandoburli.procurement.component.chat.ConversationMemory;

/** Replies, an in-memory session log and a client that always finds art. 75. */
final class AnswerFixtures {

    static final String VALID = """
        {"text":"The tender can be waived in the cases of art. 75.",
         "citations":[{"document":"Law 14.133/2021","reference":"art. 75"}],
         "confidence":"HIGH"}""";

    /** Matches the schema, but breaks a business rule: the text is blank. */
    static final String BLANK_TEXT = """
        {"text":" ","citations":[],"confidence":"LOW"}""";

    static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private AnswerFixtures() {
    }

    static SessionService sessions() {
        return DefaultSessionService.builder().sessionRepository(InMemorySessionRepository.builder().build()).build();
    }

    static ConversationMemory memory(SessionService sessions) {
        return new ConversationMemory(sessions, SessionTurnAdvisor.builder(sessions).build());
    }

    static String newSession() {
        return UUID.randomUUID().toString();
    }

    /** A ChatClient with the RAG advisor over a retriever that always finds art. 75. */
    static ChatClient client(ChatModel model) {
        Document art75 = Document.builder()
            .text("Law 14.133/2021\nArt. 75. É dispensável a licitação:")
            .metadata(Map.of("source", "norm", "norm", "law-14133", "title", "Law 14.133/2021", "article", 75))
            .build();
        return ChatClient.builder(model)
            .defaultAdvisors(RetrievalAugmentationAdvisor.builder().documentRetriever(query -> List.of(art75)).build())
            .build();
    }
}
