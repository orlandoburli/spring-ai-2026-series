package br.com.orlandoburli.procurement.config;

import br.com.orlandoburli.procurement.model.cost.Stage;
import br.com.orlandoburli.procurement.client.ModelCallAdvisors;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.toolsearch.ToolSearchToolCallingAdvisor;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.toolsearch.index.regex.RegexToolIndex;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

import br.com.orlandoburli.procurement.component.guard.GuardedTools;
import br.com.orlandoburli.procurement.component.chat.TodayAdvisor;
import br.com.orlandoburli.procurement.tool.ContractTool;

/**
 * One ChatClient for every model: the model is a per-request option. Before each question the
 * RAG advisor searches the index and adds what it finds to the prompt, and the model can call
 * the contract tools. A second client, with neither the search nor the system prompt, resumes
 * a conversation that paused on a tool call: its messages already carry both.
 */
@Configuration(proxyBeanMethods = false)
@Profile("!worker")
public class ChatConfiguration {

    @Bean
    @Primary
    public ChatClient chatClient(ChatClient.Builder builder, RetrievalAugmentationAdvisor retrieval, List<ContractTool> tools,
            ToolCallingManager toolCalls, GuardedTools guarded,
            @Value("${procurement.tools.search:false}") boolean toolSearch, ModelCallAdvisors calls) {
        builder.defaultSystem(SystemPrompt.TEXT)
            .defaultAdvisors(new TodayAdvisor(Clock.system(ZoneId.of("America/Sao_Paulo"))), retrieval,
                    calls.at(Stage.ANSWER))
            .defaultTools((Object[]) guarded.wrap(tools.toArray()));
        return withToolSearch(builder, toolCalls, toolSearch).build();
    }

    @Bean
    public ChatClient resumeChatClient(ChatClient.Builder builder, List<ContractTool> tools, ToolCallingManager toolCalls,
            GuardedTools guarded, @Value("${procurement.tools.search:false}") boolean toolSearch,
            ModelCallAdvisors calls) {
        builder.defaultAdvisors(calls.at(Stage.ANSWER)).defaultTools((Object[]) guarded.wrap(tools.toArray()));
        return withToolSearch(builder, toolCalls, toolSearch).build();
    }

    /**
     * Sends the model one search tool in place of every definition. Set only on these two
     * clients: the auto-configuration would also put it on the ones retrieval uses, which
     * have no conversation id to index the tools under.
     */
    private static ChatClient.Builder withToolSearch(ChatClient.Builder builder, ToolCallingManager toolCalls,
            boolean enabled) {
        if (enabled) {
            builder.defaultAdvisors(ToolSearchToolCallingAdvisor.builder()
                .toolCallingManager(toolCalls)
                .toolIndex(new RegexToolIndex())
                .build());
        }
        return builder;
    }
}
