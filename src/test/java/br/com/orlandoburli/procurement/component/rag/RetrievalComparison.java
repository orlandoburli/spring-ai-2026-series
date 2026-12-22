package br.com.orlandoburli.procurement.component.rag;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.postretrieval.document.DocumentPostProcessor;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import br.com.orlandoburli.procurement.config.NormsProperties;
import br.com.orlandoburli.procurement.config.QueryStages;
import br.com.orlandoburli.procurement.config.RetrievalProperties;
import br.com.orlandoburli.procurement.dao.FullTextSearch;

/**
 * {@code make compare}: runs every question with the modules turned on one at a time. It
 * calls the model and reads the index, so it needs OPENCODE_API_KEY and the database, and
 * it is not part of {@code make test}.
 */
@SpringBootTest(properties = "logging.level.br.com.orlandoburli.procurement.rag=DEBUG")
@EnabledIfSystemProperty(named = "compare", matches = "true")
class RetrievalComparison {

    private final ModelCallLog calls = new ModelCallLog();

    @Autowired
    ChatModel model;

    @Autowired
    VectorStore vectorStore;

    @Autowired
    NormsProperties norms;

    @Autowired
    RetrievalProperties properties;

    @Autowired
    HybridDocumentRetriever hybrid;

    @Autowired
    FullTextSearch search;

    @Test
    void compare() throws Exception {
        List<ComparisonQuestion> questions = ComparisonQuestions.load();
        var runner = new ComparisonRunner(questions);
        ChatClient.Builder helper = QueryStages.helper(ChatClient.builder(calls.recording(model)));
        var filters = new FilterExtractor(helper.clone(), norms);
        var rewriter = QueryStages.rewriter(helper);
        var expander = QueryStages.expander(helper);
        var reranker = new LlmDocumentReranker(helper.clone(), properties.topK(), properties.rerankChars());
        DocumentPostProcessor first = (query, documents) -> documents.stream().limit(properties.topK()).toList();
        DocumentRetriever vector = VectorStoreDocumentRetriever.builder()
            .vectorStore(vectorStore)
            .topK(6)
            .similarityThreshold(0.5)
            .build();

        // Part 3 is the advisor's search alone: the question as typed, six results, threshold 0.5.
        List<String> report = new ArrayList<>();
        report.add(runner.row("Part 3: QuestionAnswerAdvisor", question -> vectorStore.similaritySearch(
                SearchRequest.builder().query(question).topK(6).similarityThreshold(0.5).build())));

        report.add(runner.row("+ rewrite", ComparedRetrievals.of(RetrievalAugmentationAdvisor.builder()
            .queryTransformers(rewriter)
            .documentRetriever(vector)
            .documentPostProcessors(first))));
        report.add(runner.row("+ multi-query", ComparedRetrievals.of(RetrievalAugmentationAdvisor.builder()
            .queryTransformers(rewriter)
            .queryExpander(expander)
            .documentRetriever(vector)
            .documentPostProcessors(first))));
        report.add(runner.row("+ filters", ComparedRetrievals.of(RetrievalAugmentationAdvisor.builder()
            .queryTransformers(filters, rewriter)
            .queryExpander(expander)
            .documentRetriever(vector)
            .documentPostProcessors(first))));
        report.add(runner.row("+ hybrid search", ComparedRetrievals.of(RetrievalAugmentationAdvisor.builder()
            .queryTransformers(filters, rewriter)
            .queryExpander(expander)
            .documentRetriever(hybrid)
            .documentPostProcessors(first))));
        calls.clear();
        report.add(runner.row("+ reranking (full pipeline)", ComparedRetrievals.of(RetrievalAugmentationAdvisor.builder()
            .queryTransformers(filters, rewriter)
            .queryExpander(expander)
            .documentRetriever(hybrid)
            .documentPostProcessors(reranker, new AmountUpdates(search)))));

        System.out.println("\n| Configuration | Questions answered (of " + questions.size() + ") | Median retrieval time |");
        System.out.println("| --- | --- | --- |");
        report.forEach(System.out::println);
        calls.print();
    }
}
