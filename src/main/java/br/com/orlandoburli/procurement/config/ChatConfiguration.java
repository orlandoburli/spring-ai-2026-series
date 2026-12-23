package br.com.orlandoburli.procurement.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * One ChatClient for every model: the model is a per-request option. Before each call the
 * RAG advisor searches the index and adds what it finds to the prompt.
 */
@Configuration(proxyBeanMethods = false)
@Profile("!worker")
public class ChatConfiguration {

    private static final String SYSTEM_PROMPT = """
        You answer questions about Brazilian public procurement, using only the documents
        provided with the question. If they do not answer it, say so and cite nothing.
        Documents that start with "Art." are articles of Brazilian Law 14.133/2021. Cite
        one with document "Brazilian Law 14.133/2021" and reference "art. N".
        Documents that give a control number are contracts published on PNCP. Cite one
        with document "PNCP" and, as the reference, its control number exactly as written.
        Never cite a document that was not provided.
        Write the text and the caveat in the language of the question, even when the documents
        and tool results are in Portuguese.""";

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder, VectorStore vectorStore) {
        return builder
            .defaultSystem(SYSTEM_PROMPT)
            .defaultAdvisors(retrieval(vectorStore))
            .build();
    }

    public static QuestionAnswerAdvisor retrieval(VectorStore vectorStore) {
        return QuestionAnswerAdvisor.builder(vectorStore)
            .searchRequest(SearchRequest.builder()
                .topK(6)
                .similarityThreshold(0.5)
                .build())
            .build();
    }
}
