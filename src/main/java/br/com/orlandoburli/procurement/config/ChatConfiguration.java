package br.com.orlandoburli.procurement.config;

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
public class ChatConfiguration {

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder, RetrievalAugmentationAdvisor retrieval) {
        return builder
            .defaultSystem(SystemPrompt.TEXT)
            .defaultAdvisors(retrieval)
            .build();
    }
}
