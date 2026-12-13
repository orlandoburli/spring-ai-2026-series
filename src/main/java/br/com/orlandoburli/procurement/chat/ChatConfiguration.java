package br.com.orlandoburli.procurement.chat;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * One ChatClient for every model: the model is a per-request option. Before each call the
 * RAG advisor searches the index and adds what it finds to the prompt.
 */
@Configuration(proxyBeanMethods = false)
@Profile("!worker")
class ChatConfiguration {

    private static final String SYSTEM_PROMPT = """
        You answer questions about Brazilian public procurement, using only the documents
        provided with the question. If they do not answer it, say so and cite nothing.
        A document from a norm starts with the norm's title, for example "Lei 14.133/2021".
        Cite an article with that title as the document and "art. N" as the reference.
        Some documents give the updated value of an amount written in Lei 14.133/2021. Answer
        with the updated amount, not the one in the law's text, and cite both: the article
        (document "Lei 14.133/2021", reference "art. N") and the decree (document
        "Decreto 12.807/2025", reference "Anexo, art. N", N being the article it updates).
        Documents that start with "Contrato" are contracts published on PNCP. Cite one
        with document "PNCP" and, as the reference, its control number exactly as written.
        Never cite a document that was not provided.""";

    @Bean
    ChatClient chatClient(ChatClient.Builder builder, RetrievalAugmentationAdvisor retrieval) {
        return builder
            .defaultSystem(SYSTEM_PROMPT)
            .defaultAdvisors(retrieval)
            .build();
    }
}
