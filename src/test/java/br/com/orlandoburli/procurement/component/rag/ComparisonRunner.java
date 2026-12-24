package br.com.orlandoburli.procurement.component.rag;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.ai.document.Document;

/** Runs every question through one configuration and reports it as a table row. */
final class ComparisonRunner {

    /** Questions that run at the same time. */
    private static final int PARALLEL = 4;

    private final List<ComparisonQuestion> questions;

    ComparisonRunner(List<ComparisonQuestion> questions) {
        this.questions = questions;
    }

    String row(String configuration, ComparedRetrieval retrieval) throws InterruptedException, ExecutionException {
        List<ComparisonRun> runs = run(retrieval);
        String row = "| %s | %d | %s |".formatted(configuration, runs.stream().filter(ComparisonRun::answered).count(),
                Timings.seconds(Timings.median(runs.stream().map(ComparisonRun::time).toList())));
        System.out.println(row + "  missed: "
                + runs.stream().filter(r -> !r.answered()).map(ComparisonRun::number).toList() + ", slowest "
                + Timings.seconds(runs.stream().map(ComparisonRun::time).max(Duration::compareTo).orElseThrow()));
        return row;
    }

    private List<ComparisonRun> run(ComparedRetrieval retrieval) throws InterruptedException, ExecutionException {
        try (var executor = Executors.newFixedThreadPool(PARALLEL)) {
            List<Future<ComparisonRun>> futures = new ArrayList<>();
            for (int i = 0; i < questions.size(); i++) {
                int number = i + 1;
                ComparisonQuestion question = questions.get(i);
                futures.add(executor.submit(() -> {
                    long start = System.nanoTime();
                    List<Document> documents = retrieval.retrieve(question.question());
                    Duration time = Duration.ofNanos(System.nanoTime() - start);
                    boolean answered = documents.stream()
                        .map(DocumentKeys::of)
                        .anyMatch(question.expected()::contains);
                    return new ComparisonRun(number, answered, time);
                }));
            }
            List<ComparisonRun> runs = new ArrayList<>();
            for (Future<ComparisonRun> future : futures) {
                runs.add(future.get());
            }
            return runs;
        }
    }
}
