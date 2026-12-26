package br.com.orlandoburli.procurement.eval.report;

import br.com.orlandoburli.procurement.eval.model.Metrics;
import br.com.orlandoburli.procurement.eval.model.RunResult;
import java.util.ArrayList;
import java.util.List;

/** What fails the build: any hard failure, or a soft metric that dropped more than noise. */
public final class Gate {

    private static final double POINTS = 2;
    /** One case of the 21 with required facts is 4.8 points, and one flaky case is noise. */
    private static final double FACT_POINTS = 5;
    private static final double MEAN = 0.2;

    private Gate() {
    }

    public static List<String> reasons(List<List<RunResult>> cases, Metrics now, Metrics baseline) {
        List<String> reasons = new ArrayList<>();
        long broken = cases.stream()
            .filter(runs -> runs.stream().anyMatch(run -> !run.hardFailures().isEmpty()))
            .count();
        if (broken > 0) {
            reasons.add(broken + " cases broke a hard check");
        }
        // A run of a few cases (eval.only) has no metrics to compare with the whole set's.
        if (!System.getProperty("eval.only", "").isEmpty()) {
            return reasons;
        }
        drop("retrieval", baseline.retrieval(), now.retrieval(), POINTS, reasons);
        drop("facts", baseline.facts(), now.facts(), FACT_POINTS, reasons);
        drop("faithfulness", baseline.faithfulness(), now.faithfulness(), MEAN, reasons);
        drop("relevance", baseline.relevance(), now.relevance(), MEAN, reasons);
        return reasons;
    }

    private static void drop(String metric, double before, double now, double allowed, List<String> reasons) {
        if (before - now > allowed + 1e-9) {
            reasons.add("%s dropped from %s to %s".formatted(metric, before, now));
        }
    }
}
