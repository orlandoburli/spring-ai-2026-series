package br.com.orlandoburli.procurement.rag;

import java.util.List;
import java.util.stream.Collectors;
import br.com.orlandoburli.procurement.ingest.NormsProperties;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;
import org.springframework.ai.rag.postretrieval.document.DecisionDocumentReranker;
import org.springframework.ai.rag.postretrieval.document.DocumentPostProcessor;
import org.springframework.ai.rag.preretrieval.query.expansion.MultiQueryExpander;
import org.springframework.ai.rag.preretrieval.query.expansion.QueryExpander;
import org.springframework.ai.rag.preretrieval.query.transformation.CompressionQueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.ai.rag.retrieval.join.ConcatenationDocumentJoiner;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** The stages between the question and the prompt. */
@Configuration(proxyBeanMethods = false)
@Profile("!worker")
class RagConfiguration {

    private static final String REWRITE_PROMPT = """
        Rewrite the question below as a query for a {target} of Brazilian public procurement
        documents: laws, decrees and contracts published on PNCP.
        - Keep the language of the question.
        - Use the terms the documents use, such as dispensa de licitação, pregão, registro de preços.
        - Keep every number, article, control number, state, place, amount and date exactly as written.
        - Drop greetings and context that do not change the answer.
        Reply with the query only.

        Question: {query}
        Query:""";

    private static final String COMPRESSION_PROMPT = """
        Rewrite the follow-up question below as one question that can be understood without
        the conversation, about Brazilian public procurement.
        - Keep the language of the follow-up.
        - Take from the conversation only what the follow-up leaves out: the subject, the norm,
          the year, the place. Do not answer it.
        - Keep every number, article, control number, state, amount and date exactly as written.
        - If it already stands alone, reply with it unchanged.
        Reply with the question only.

        Conversation:
        {history}

        Follow-up: {query}
        Question:""";

    /** After the session's turn advisor (+200) and before the tool loop (+300). */
    static final int ORDER = ToolCallingAdvisor.DEFAULT_ORDER - 50;

    @Bean
    RetrievalAugmentationAdvisor ragAdvisor(ChatClient.Builder builder, NormsProperties norms,
            HybridDocumentRetriever retriever, DocumentPostProcessor reranker, AmountUpdates amounts) {
        ChatClient.Builder helper = helper(builder);
        return RetrievalAugmentationAdvisor.builder()
            // A follow-up is completed first. The filters come before the rewrite, so they
            // are read from the question as asked, not from the search terms.
            .queryTransformers(compression(helper), new FilterExtractor(helper.clone(), norms), rewriter(helper))
            .queryExpander(expander(helper))
            .documentRetriever(retriever)
            .documentJoiner(new ConcatenationDocumentJoiner())
            .documentPostProcessors(reranker, amounts)
            .queryAugmenter(augmenter())
            // Outside the tool loop, so a question searches once, however many tools it calls.
            .order(ORDER)
            .build();
    }

    @Bean
    DocumentPostProcessor reranker(ChatClient.Builder builder, RetrievalProperties properties,
            ObjectProvider<DecisionModel> decisions) {
        if (properties.reranker() == RetrievalProperties.Reranker.DECISION) {
            return DecisionDocumentReranker.builder(decisions.getObject()).topK(properties.topK()).build();
        }
        return new LlmDocumentReranker(helper(builder), properties.topK(), properties.rerankChars());
    }

    /** Temperature 0: the same question should be rewritten, expanded and ranked the same way. */
    static ChatClient.Builder helper(ChatClient.Builder builder) {
        return builder.clone().defaultOptions(ChatOptions.builder().temperature(0.0));
    }

    static QueryTransformer compression(ChatClient.Builder helper) {
        return new FollowUpCompression(CompressionQueryTransformer.builder()
            .chatClientBuilder(helper.clone())
            .promptTemplate(new PromptTemplate(COMPRESSION_PROMPT))
            .build());
    }

    static RewriteQueryTransformer rewriter(ChatClient.Builder helper) {
        return RewriteQueryTransformer.builder()
            .chatClientBuilder(helper.clone())
            .promptTemplate(new PromptTemplate(REWRITE_PROMPT))
            .build();
    }

    /**
     * The model sometimes returns a version equal to the original or to another one, and the
     * advisor fails on a repeated query because it keys the results by query.
     */
    static QueryExpander expander(ChatClient.Builder helper) {
        return distinct(MultiQueryExpander.builder().chatClientBuilder(helper.clone()).numberOfQueries(2).build());
    }

    static QueryExpander distinct(QueryExpander expander) {
        return query -> expander.expand(query).stream().distinct().toList();
    }

    /** With an empty context the model still answers, and the system prompt makes it say so. */
    static ContextualQueryAugmenter augmenter() {
        return ContextualQueryAugmenter.builder()
            .allowEmptyContext(true)
            .documentFormatter(documents -> documents.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n---\n\n")))
            .build();
    }
}
