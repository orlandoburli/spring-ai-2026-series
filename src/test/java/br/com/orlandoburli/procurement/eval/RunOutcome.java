package br.com.orlandoburli.procurement.eval;

import br.com.orlandoburli.procurement.eval.model.Baseline;
import br.com.orlandoburli.procurement.eval.model.RunResult;
import br.com.orlandoburli.procurement.eval.report.EvalReport;
import br.com.orlandoburli.procurement.eval.report.Gate;
import br.com.orlandoburli.procurement.eval.report.Scores;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Compares a run with the baseline and writes the report; with {@code eval.baseline}, a new one. */
record RunOutcome(List<List<RunResult>> results, String answerModel, String judgeModel, long tokens,
        double seconds, EvalSpend spend) {

    private static final Path OUTPUT = Path.of("target/eval");

    List<String> publish(JudgeSamples samples) throws IOException {
        Files.createDirectories(OUTPUT);
        samples.write(OUTPUT.resolve("judge-samples.yaml"));
        var now = Scores.of(results);
        var baseline = BaselineFile.read().orElse(new Baseline(answerModel, judgeModel, now));
        var reasons = Gate.reasons(results, now, baseline.metrics());
        var times = results.stream().flatMap(List::stream).mapToDouble(RunResult::seconds).sorted().toArray();
        String totals = "%d cases, run twice, in %.0f s. Median answer %.1f s. %d model tokens. Answers: %s. Judge: %s."
            .formatted(results.size(), seconds, times.length == 0 ? 0 : times[times.length / 2], tokens,
                    answerModel, judgeModel)
            + "\n\n" + spend.line();
        String report = EvalReport.of(results, now, baseline.metrics(), reasons, totals);
        Files.writeString(OUTPUT.resolve("report.md"), report);
        System.out.println(report);
        if (Boolean.getBoolean("eval.baseline")) {
            BaselineFile.write(new Baseline(answerModel, judgeModel, now));
            // A new baseline cannot excuse a broken rule.
            return reasons.stream().filter(reason -> reason.contains("hard check")).toList();
        }
        return reasons;
    }
}
