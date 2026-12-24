package br.com.orlandoburli.procurement.eval.report;

import br.com.orlandoburli.procurement.eval.model.Metrics;
import br.com.orlandoburli.procurement.eval.model.RunResult;
import java.util.List;

/** The Markdown of {@code target/eval/report.md}. */
public final class EvalReport {

    private EvalReport() {
    }

    public static String of(List<List<RunResult>> cases, Metrics now, Metrics baseline, List<String> reasons,
            String totals) {
        var report = new StringBuilder("# Evaluation: ").append(reasons.isEmpty() ? "passed" : "FAILED");
        reasons.forEach(reason -> report.append("\n- ").append(reason));
        report.append("\n\n| Metric | Baseline | This run |\n| --- | --- | --- |\n");
        row(report, "Retrieval (% of cases)", baseline.retrieval(), now.retrieval());
        row(report, "Required facts (% of cases)", baseline.facts(), now.facts());
        row(report, "Judge faithfulness (1-5)", baseline.faithfulness(), now.faithfulness());
        row(report, "Judge relevance (1-5)", baseline.relevance(), now.relevance());
        report.append('\n').append(totals).append('\n');
        CaseSections.append(report, cases);
        return report.toString();
    }

    private static void row(StringBuilder report, String name, double before, double now) {
        report.append("| %s | %s | %s |\n".formatted(name, before, now));
    }
}
