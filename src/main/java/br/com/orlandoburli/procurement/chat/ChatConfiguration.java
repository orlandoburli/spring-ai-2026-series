package br.com.orlandoburli.procurement.chat;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** One ChatClient for every model: the model is a per-request option. */
@Configuration(proxyBeanMethods = false)
class ChatConfiguration {

    private static final String SYSTEM_PROMPT = """
        You answer questions about Brazilian public procurement.
        Each citation names a document and a reference inside it, for example
        "Lei 14.133/2021" and "art. 75". Do not invent citations.""";

    @Bean
    ChatClient chatClient(ChatClient.Builder builder) {
        return builder.defaultSystem(SYSTEM_PROMPT).build();
    }
}
