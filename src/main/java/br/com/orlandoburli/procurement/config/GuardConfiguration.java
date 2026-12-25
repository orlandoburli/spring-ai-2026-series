package br.com.orlandoburli.procurement.config;

import br.com.orlandoburli.procurement.model.cost.Stage;
import br.com.orlandoburli.procurement.component.rag.DegradationPolicy;
import br.com.orlandoburli.procurement.client.ModelCallAdvisors;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import br.com.orlandoburli.procurement.component.guard.Guardrails;
import br.com.orlandoburli.procurement.component.guard.LlmQuestionClassifier;
import br.com.orlandoburli.procurement.component.guard.QuestionClassifier;

/** The guards, and the classifier one of them asks. */
@Configuration(proxyBeanMethods = false)
@Profile("!worker")
public class GuardConfiguration {

    @Bean
    public QuestionClassifier questionClassifier(ChatClient.Builder builder,
            @Value("${assistant.guard.input-classifier:true}") boolean enabled, ModelCallAdvisors calls,
            DegradationPolicy degradation) {
        if (!enabled) {
            return (question, previous) -> LlmQuestionClassifier.allow("classifier disabled");
        }
        return new LlmQuestionClassifier(
                QueryStages.helper(builder).defaultAdvisors(calls.at(Stage.INPUT_GUARD)).build(), degradation);
    }

    @Bean
    public Guardrails guardrails(QuestionClassifier classifier) {
        return Guardrails.standard(classifier);
    }
}
