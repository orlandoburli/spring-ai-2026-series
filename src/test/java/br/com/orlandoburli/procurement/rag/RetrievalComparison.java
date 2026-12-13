package br.com.orlandoburli.procurement.rag;

import java.io.InputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import br.com.orlandoburli.procurement.ingest.NormsProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.postretrieval.document.DocumentPostProcessor;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;

/**
 * {@code make compare}: runs every question with the modules turned on one at a time. It
 * calls the model and reads the index, so it needs OPENCODE_API_KEY and the database, and
 * it is not part of {@code make test}.
 */
@SpringBootTest(properties = "logging.level.br.com.orlandoburli.procurement.rag=DEBUG")
@EnabledIfSystemProperty(named = "compare", matches = "true")
class RetrievalComparison {

    /** Questions that run at the same time. */
    private static final int PARALLEL = 4;

    record Question(String kind, String question, List<String> expected) {
    }

    record Run(int number, boolean answered, Duration time) {
    }

    record Call(String stage, Duration time, int input, int output) {
    }

    private final ConcurrentLinkedQueue<Call> calls = new ConcurrentLinkedQueue<>();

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
        List<Question> questions = questions();
        ChatClient.Builder helper = RagConfiguration.helper(ChatClient.builder(recording()));
        var filters = new FilterExtractor(helper.clone(), norms);
        var rewriter = RagConfiguration.rewriter(helper);
        var expander = RagConfiguration.expander(helper);
        var reranker = new LlmDocumentReranker(helper.clone(), properties.topK(), properties.rerankChars());
        DocumentPostProcessor first = (query, documents) -> documents.stream().limit(properties.topK()).toList();
        DocumentRetriever vector = VectorStoreDocumentRetriever.builder()
            .vectorStore(vectorStore)
            .topK(6)
            .similarityThreshold(0.5)
            .build();

        // Part 3 is the advisor's search alone: the question as typed, six results, threshold 0.5.
        List<String> report = new ArrayList<>();
        report.add(row("Part 3: QuestionAnswerAdvisor", run(questions, question -> vectorStore.similaritySearch(
                SearchRequest.builder().query(question).topK(6).similarityThreshold(0.5).build()))));

        report.add(row("+ rewrite", run(questions, advisor(RetrievalAugmentationAdvisor.builder()
            .queryTransformers(rewriter)
            .documentRetriever(vector)
            .documentPostProcessors(first)))));
        report.add(row("+ multi-query", run(questions, advisor(RetrievalAugmentationAdvisor.builder()
            .queryTransformers(rewriter)
            .queryExpander(expander)
            .documentRetriever(vector)
            .documentPostProcessors(first)))));
        report.add(row("+ filters", run(questions, advisor(RetrievalAugmentationAdvisor.builder()
            .queryTransformers(filters, rewriter)
            .queryExpander(expander)
            .documentRetriever(vector)
            .documentPostProcessors(first)))));
        report.add(row("+ hybrid search", run(questions, advisor(RetrievalAugmentationAdvisor.builder()
            .queryTransformers(filters, rewriter)
            .queryExpander(expander)
            .documentRetriever(hybrid)
            .documentPostProcessors(first)))));
        calls.clear();
        report.add(row("+ reranking (full pipeline)", run(questions, advisor(RetrievalAugmentationAdvisor.builder()
            .queryTransformers(filters, rewriter)
            .queryExpander(expander)
            .documentRetriever(hybrid)
            .documentPostProcessors(reranker, new AmountUpdates(search))))));

        System.out.println("\n| Configuration | Questions answered (of " + questions.size() + ") | Median retrieval time |");
        System.out.println("| --- | --- | --- |");
        report.forEach(System.out::println);
        System.out.println("\nFull pipeline, per model call (median time, mean tokens):");
        calls.stream().map(Call::stage).distinct().sorted().forEach(stage -> {
            List<Call> of = calls.stream().filter(call -> call.stage().equals(stage)).toList();
            System.out.printf("  %-8s %d calls, %s, %.0f in, %.0f out%n", stage, of.size(),
                    seconds(median(of.stream().map(Call::time).toList())),
                    of.stream().mapToInt(Call::input).average().orElse(0),
                    of.stream().mapToInt(Call::output).average().orElse(0));
        });
    }

    private interface Retrieval {
        List<Document> retrieve(String question);
    }

    @SuppressWarnings("unchecked")
    private Retrieval advisor(RetrievalAugmentationAdvisor.Builder builder) {
        RetrievalAugmentationAdvisor advisor = builder.queryAugmenter(RagConfiguration.augmenter()).build();
        return question -> {
            ChatClientRequest request = ChatClientRequest.builder().prompt(new Prompt(question)).build();
            return (List<Document>) advisor.before(request, null).context()
                .get(RetrievalAugmentationAdvisor.DOCUMENT_CONTEXT);
        };
    }

    private List<Run> run(List<Question> questions, Retrieval retrieval) throws Exception {
        try (var executor = Executors.newFixedThreadPool(PARALLEL)) {
            List<Future<Run>> futures = new ArrayList<>();
            for (int i = 0; i < questions.size(); i++) {
                int number = i + 1;
                Question question = questions.get(i);
                futures.add(executor.submit(() -> {
                    long start = System.nanoTime();
                    List<Document> documents = retrieval.retrieve(question.question());
                    Duration time = Duration.ofNanos(System.nanoTime() - start);
                    boolean answered = documents.stream()
                        .map(RetrievalComparison::key)
                        .anyMatch(question.expected()::contains);
                    return new Run(number, answered, time);
                }));
            }
            List<Run> runs = new ArrayList<>();
            for (Future<Run> future : futures) {
                runs.add(future.get());
            }
            return runs;
        }
    }

    private static String row(String configuration, List<Run> runs) {
        String row = "| %s | %d | %s |".formatted(configuration, runs.stream().filter(Run::answered).count(),
                seconds(median(runs.stream().map(Run::time).toList())));
        System.out.println(row + "  missed: " + runs.stream().filter(r -> !r.answered()).map(Run::number).toList()
                + ", slowest " + seconds(runs.stream().map(Run::time).max(Duration::compareTo).orElseThrow()));
        return row;
    }

    private static Duration median(List<Duration> times) {
        return times.stream().sorted().toList().get(times.size() / 2);
    }

    private static String seconds(Duration time) {
        return "%.2f s".formatted(time.toMillis() / 1000.0);
    }

    private static String key(Document document) {
        Map<String, Object> metadata = document.getMetadata();
        if (metadata.get("numeroControlePNCP") instanceof String number) {
            return "pncp/" + number;
        }
        if (metadata.get("dispositivo") instanceof String provision) {
            return metadata.get("norma") + "/" + provision;
        }
        Object suffix = metadata.get("sufixo");
        return metadata.get("norma") + "/art-" + metadata.get("artigo") + (suffix == null ? "" : "-" + suffix);
    }

    private static List<Question> questions() throws Exception {
        try (InputStream in = new ClassPathResource("retrieval-questions.yaml").getInputStream()) {
            List<Map<String, Object>> items = new Yaml().load(in);
            return items.stream().map(item -> new Question((String) item.get("kind"),
                    (String) item.get("question"), strings(item.get("expected")))).toList();
        }
    }

    private static List<String> strings(Object value) {
        return ((List<?>) value).stream().map(String::valueOf).toList();
    }

    /** The application's model, noting the time and tokens of each call. */
    private ChatModel recording() {
        return new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                long start = System.nanoTime();
                ChatResponse response = model.call(prompt);
                var usage = response.getMetadata().getUsage();
                calls.add(new Call(stage(prompt), Duration.ofNanos(System.nanoTime() - start),
                        usage.getPromptTokens(), usage.getCompletionTokens()));
                return response;
            }

            @Override
            public ChatOptions getOptions() {
                return model.getOptions();
            }
        };
    }

    private static String stage(Prompt prompt) {
        String text = prompt.getContents();
        if (text.contains("Extract search filters")) {
            return "filters";
        }
        if (text.contains("Score how well")) {
            return "rerank";
        }
        return text.contains("Rewrite the question") ? "rewrite" : "expand";
    }
}
