package br.com.orlandoburli.procurement.chat;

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

import br.com.orlandoburli.procurement.tools.ContractTools;

/**
 * One ChatClient for every model: the model is a per-request option. Before each question the
 * RAG advisor searches the index and adds what it finds to the prompt, and the model can call
 * the contract tools. A second client, with neither the search nor the system prompt, resumes
 * a conversation that paused on a tool call: its messages already carry both.
 */
@Configuration(proxyBeanMethods = false)
@Profile("!worker")
class ChatConfiguration {

    private static final String SYSTEM_PROMPT = """
        You answer questions about Brazilian public procurement, using only the documents
        provided with the question and the results of your tools. If neither answers it,
        say so and cite nothing.
        The documents provided are a small sample: never count or add them up. For how many,
        how much, the largest contracts, the biggest suppliers or comparing them, call the tools. When the user
        names an agency, find its CNPJ first. The tools only see the contracts PNCP published
        on the days they list in publicacoesCarregadas: say so when answering, and say that
        the numbers are partial when those days do not cover what was asked. A contract is
        often published weeks after it is signed, so never call a period complete unless the
        loaded days also go well past its end. When a tool found
        contracts, answer with them: do not start a download just to complete a period.
        Never repeat a call with other dates to look for more.
        Cite a tool result with document "TOOL" and, as the reference, the tool name followed
        by the values of its arguments, for example
        "totaisDoOrgao(12345678000190, 2026-01-01, 2026-01-31)". A contract a tool returned
        can also be cited as a PNCP contract.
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
    @Primary
    ChatClient chatClient(ChatClient.Builder builder, RetrievalAugmentationAdvisor retrieval, ContractTools tools,
            ToolCallingManager toolCalls, @Value("${procurement.tools.search:false}") boolean toolSearch) {
        builder.defaultSystem(SYSTEM_PROMPT)
            .defaultAdvisors(retrieval)
            .defaultTools(tools);
        return withToolSearch(builder, toolCalls, toolSearch).build();
    }

    @Bean
    ChatClient resumeChatClient(ChatClient.Builder builder, ContractTools tools, ToolCallingManager toolCalls,
            @Value("${procurement.tools.search:false}") boolean toolSearch) {
        builder.defaultTools(tools);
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
