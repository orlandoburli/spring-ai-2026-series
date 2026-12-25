package br.com.orlandoburli.procurement.eval.report;

import br.com.orlandoburli.procurement.model.judge.JudgeVerdict;
import br.com.orlandoburli.procurement.eval.model.Metrics;
import br.com.orlandoburli.procurement.eval.model.RunResult;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/** The soft metrics of a whole run. A case passes a check only when it passes every time. */
public final class Scores {

    private Scores() {
    }

    public static Metrics of(List<List<RunResult>> cases) {
        return new Metrics(percent(cases, RunResult::retrieved), percent(cases, RunResult::facts),
                mean(cases, JudgeVerdict::faithfulness), mean(cases, JudgeVerdict::relevance));
    }

    private static double percent(List<List<RunResult>> cases, Function<RunResult, Boolean> check) {
        var measured = cases.stream()
            .filter(runs -> runs.stream().anyMatch(run -> check.apply(run) != null))
            .toList();
        long passed = measured.stream()
            .filter(runs -> runs.stream().allMatch(run -> Boolean.TRUE.equals(check.apply(run))))
            .count();
        return measured.isEmpty() ? 0 : Math.round(1000.0 * passed / measured.size()) / 10.0;
    }

    private static double mean(List<List<RunResult>> cases, ToIntFunction<JudgeVerdict> score) {
        double mean = cases.stream()
            .flatMap(List::stream)
            .map(RunResult::verdict)
            .filter(Objects::nonNull)
            .mapToInt(score)
            .average()
            .orElse(0);
        return Math.round(mean * 100) / 100.0;
    }
}
