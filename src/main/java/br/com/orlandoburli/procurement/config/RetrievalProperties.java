package br.com.orlandoburli.procurement.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import br.com.orlandoburli.procurement.model.rag.RerankerType;

/**
 * @param candidates per search, and after fusing the vector and full-text results
 * @param topK documents that reach the prompt
 * @param rerankChars of each candidate, sent to the reranker
 */
@ConfigurationProperties("procurement.retrieval")
public record RetrievalProperties(
        @DefaultValue("20") int candidates,
        @DefaultValue("6") int topK,
        @DefaultValue("1500") int rerankChars,
        @DefaultValue("llm") RerankerType reranker) {
}
