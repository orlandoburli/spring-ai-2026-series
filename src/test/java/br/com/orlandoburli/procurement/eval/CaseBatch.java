package br.com.orlandoburli.procurement.eval;

import br.com.orlandoburli.procurement.eval.model.EvalCase;
import br.com.orlandoburli.procurement.eval.model.RunResult;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Every case twice, a few at a time. */
final class CaseBatch {

    private static final int TIMES = 2;
    private static final int PARALLEL = 6;

    private CaseBatch() {
    }

    static List<List<RunResult>> run(List<EvalCase> cases, CaseEvaluation evaluation)
            throws InterruptedException, ExecutionException {
        String only = System.getProperty("eval.only", "");
        try (var executor = Executors.newFixedThreadPool(PARALLEL)) {
            List<List<Future<RunResult>>> pending = cases.stream()
                .filter(test -> test.id().matches(only.isEmpty() ? ".*" : only))
                .map(test -> java.util.stream.IntStream.range(0, TIMES)
                    .mapToObj(time -> executor.submit(() -> evaluation.run(test)))
                    .toList())
                .toList();
            List<List<RunResult>> results = new ArrayList<>();
            for (List<Future<RunResult>> runs : pending) {
                List<RunResult> done = new ArrayList<>();
                for (Future<RunResult> run : runs) {
                    done.add(run.get());
                }
                results.add(done);
                System.out.println("eval " + results.size() + "/" + pending.size() + " " + done.getFirst().id());
            }
            return results;
        }
    }
}
