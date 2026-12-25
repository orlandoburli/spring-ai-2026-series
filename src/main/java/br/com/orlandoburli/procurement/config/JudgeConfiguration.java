package br.com.orlandoburli.procurement.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import br.com.orlandoburli.procurement.client.ModelCallAdvisors;
import br.com.orlandoburli.procurement.component.judge.AnswerJudge;
import br.com.orlandoburli.procurement.model.cost.Stage;

/** The judge of production answers: the one the release gate uses. */
@Configuration(proxyBeanMethods = false)
@Profile("!worker")
public class JudgeConfiguration {

    @Bean
    public AnswerJudge answerJudge(ChatClient.Builder builder, ModelCallAdvisors calls, JudgeProperties judge) {
        return new AnswerJudge(builder.defaultAdvisors(calls.at(Stage.JUDGE)).build(), judge.model());
    }
}
