package br.com.orlandoburli.procurement.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import br.com.orlandoburli.procurement.component.guard.LlmQuestionClassifier;
import br.com.orlandoburli.procurement.component.guard.QuestionClassifier;

/** The classifier in front of every question. */
@Configuration(proxyBeanMethods = false)
@Profile("!worker")
public class GuardConfiguration {

    @Bean
    public QuestionClassifier questionClassifier(ChatClient.Builder builder,
            @Value("${assistant.guard.input-classifier:true}") boolean enabled) {
        if (!enabled) {
            return (question, previous) -> LlmQuestionClassifier.allow("classifier disabled");
        }
        return new LlmQuestionClassifier(QueryStages.helper(builder).build());
    }
}
