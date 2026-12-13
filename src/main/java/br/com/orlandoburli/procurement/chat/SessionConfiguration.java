package br.com.orlandoburli.procurement.chat;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.compaction.ChatModelSummarizer;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Conversation memory: the event log is in PostgreSQL, and old turns are summarized. */
@Configuration(proxyBeanMethods = false)
@Profile("!worker")
class SessionConfiguration {

    @Bean
    ConversationMemory conversationMemory(SessionService sessions, ChatModel model, SessionProperties properties) {
        // The configured model, which is a cheap one, at temperature 0.
        ChatModelSummarizer summarizer = ChatModelSummarizer.builder(model)
            .chatOptions(model.getOptions().mutate().temperature(0.0).build())
            .build();
        return new ConversationMemory(SessionAdvisors.builder(sessions)
            .compaction(new TurnCountTrigger(properties.compactAfterTurns()),
                    WindowCompactionStrategy.builder()
                        .lastTurns(properties.keepTurns())
                        .summarizer(summarizer)
                        .build())
            .asyncCompaction(true)
            .build());
    }
}
