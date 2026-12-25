package br.com.orlandoburli.procurement.config;

import br.com.orlandoburli.procurement.model.cost.Stage;
import br.com.orlandoburli.procurement.component.rag.DegradationPolicy;
import br.com.orlandoburli.procurement.client.ModelCallAdvisors;
import java.util.function.Function;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.postretrieval.document.DecisionDocumentReranker;
import org.springframework.ai.rag.postretrieval.document.DocumentPostProcessor;
import org.springframework.ai.rag.retrieval.join.ConcatenationDocumentJoiner;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import br.com.orlandoburli.procurement.component.rag.AmountUpdates;
import br.com.orlandoburli.procurement.component.rag.FilterExtractor;
import br.com.orlandoburli.procurement.component.rag.HybridDocumentRetriever;
import br.com.orlandoburli.procurement.component.rag.LlmDocumentReranker;
import br.com.orlandoburli.procurement.model.rag.RerankerType;

/** The stages between the question and the prompt. */
@Configuration(proxyBeanMethods = false)
@Profile("!worker")
public class RagConfiguration {

    /** After the session's turn advisor (+200) and before the tool loop (+300). */
    static final int ORDER = ToolCallingAdvisor.DEFAULT_ORDER - 50;

    @Bean
    public RetrievalAugmentationAdvisor ragAdvisor(ChatClient.Builder builder, NormsProperties norms,
            HybridDocumentRetriever retriever, DocumentPostProcessor reranker, AmountUpdates amounts,
            ModelCallAdvisors calls, DegradationPolicy degradation) {
        Function<Stage, ChatClient.Builder> helper =
                stage -> QueryStages.helper(builder).defaultAdvisors(calls.at(stage));
        return RetrievalAugmentationAdvisor.builder()
            // A follow-up is completed first. The filters come before the rewrite, so they
            // are read from the question as asked, not from the search terms.
            .queryTransformers(QueryStages.compression(helper.apply(Stage.COMPRESSION), degradation),
                    new FilterExtractor(helper.apply(Stage.FILTERS), norms, degradation),
                    QueryStages.optional(QueryStages.rewriter(helper.apply(Stage.REWRITE)), degradation))
            .queryExpander(QueryStages.optional(QueryStages.expander(helper.apply(Stage.EXPANSION)), degradation))
            .documentRetriever(retriever)
            .documentJoiner(new ConcatenationDocumentJoiner())
            .documentPostProcessors(reranker, amounts)
            .queryAugmenter(QueryStages.augmenter())
            // Outside the tool loop, so a question searches once, however many tools it calls.
            .order(ORDER)
            .build();
    }

    @Bean
    public DocumentPostProcessor reranker(ChatClient.Builder builder, RetrievalProperties properties,
            ObjectProvider<DecisionModel> decisions, ModelCallAdvisors calls, DegradationPolicy degradation) {
        if (properties.reranker() == RerankerType.DECISION) {
            return DecisionDocumentReranker.builder(decisions.getObject()).topK(properties.topK()).build();
        }
        return new LlmDocumentReranker(QueryStages.helper(builder).defaultAdvisors(calls.at(Stage.RERANK)),
                properties.topK(), properties.rerankChars(), degradation);
    }
}
