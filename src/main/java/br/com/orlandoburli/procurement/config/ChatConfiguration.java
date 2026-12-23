package br.com.orlandoburli.procurement.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** One ChatClient for every model: the model is a per-request option. */
@Configuration(proxyBeanMethods = false)
@Profile("!worker")
public class ChatConfiguration {

    private static final String SYSTEM_PROMPT = """
        You answer questions about Brazilian public procurement.
        Each citation names a document and a reference inside it, for example
        "Law 14.133/2021" and "art. 75". Do not invent citations.
        Write the text and the caveat in the language of the question, even when the documents
        and tool results are in Portuguese.""";

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder.defaultSystem(SYSTEM_PROMPT).build();
    }
}
