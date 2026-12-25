package br.com.orlandoburli.procurement.config;


import br.com.orlandoburli.procurement.model.cost.Stage;
import br.com.orlandoburli.procurement.component.rag.DegradationPolicy;
import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.rag.generation.augmentation.QueryAugmenter;
import org.springframework.ai.rag.preretrieval.query.expansion.MultiQueryExpander;
import org.springframework.ai.rag.preretrieval.query.expansion.QueryExpander;
import org.springframework.ai.rag.preretrieval.query.transformation.CompressionQueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;

import br.com.orlandoburli.procurement.component.rag.DelimitedQueryAugmenter;
import br.com.orlandoburli.procurement.component.rag.FollowUpCompression;
import br.com.orlandoburli.procurement.component.rag.RagPrompts;

/** Builds the stages of the retrieval pipeline. */
public final class QueryStages {

    private QueryStages() {
    }

    /** Temperature 0: the same question should be rewritten, expanded and ranked the same way. */
    public static ChatClient.Builder helper(ChatClient.Builder builder) {
        return builder.clone().defaultOptions(ChatOptions.builder().temperature(0.0));
    }

    public static QueryTransformer compression(ChatClient.Builder helper, DegradationPolicy degradation) {
        return new FollowUpCompression(CompressionQueryTransformer.builder()
            .chatClientBuilder(helper.clone())
            .promptTemplate(new PromptTemplate(RagPrompts.COMPRESSION))
            .build(), degradation);
    }

    public static RewriteQueryTransformer rewriter(ChatClient.Builder helper) {
        return RewriteQueryTransformer.builder()
            .chatClientBuilder(helper.clone())
            .promptTemplate(new PromptTemplate(RagPrompts.REWRITE))
            .build();
    }

    /**
     * The model sometimes returns a version equal to the original or to another one, and the
     * advisor fails on a repeated query because it keys the results by query.
     */
    public static QueryExpander expander(ChatClient.Builder helper) {
        return distinct(MultiQueryExpander.builder().chatClientBuilder(helper.clone()).numberOfQueries(2).build());
    }

    public static QueryExpander distinct(QueryExpander expander) {
        return query -> expander.expand(query).stream().distinct().toList();
    }

    /** A rewrite that fails leaves the question as it is. */
    public static QueryTransformer optional(QueryTransformer rewriter, DegradationPolicy degradation) {
        return query -> degradation.orElse(Stage.REWRITE, () -> rewriter.transform(query), () -> query);
    }

    /** An expansion that fails searches with the one query. */
    public static QueryExpander optional(QueryExpander expander, DegradationPolicy degradation) {
        return query -> degradation.orElse(Stage.EXPANSION, () -> expander.expand(query), () -> List.of(query));
    }

    public static QueryAugmenter augmenter() {
        return new DelimitedQueryAugmenter();
    }
}
