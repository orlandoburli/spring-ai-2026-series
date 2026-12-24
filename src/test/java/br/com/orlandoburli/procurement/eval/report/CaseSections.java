package br.com.orlandoburli.procurement.eval.report;

import br.com.orlandoburli.procurement.eval.model.RunResult;
import java.util.List;
import java.util.function.Predicate;

/** The cases that need a look: broken, flaky, and soft misses. */
final class CaseSections {

    private CaseSections() {
    }

    static void append(StringBuilder report, List<List<RunResult>> cases) {
        section(report, "Hard failures", cases, runs -> runs.stream().anyMatch(CaseSections::broke),
                CaseSections::broke);
        section(report, "Flaky (passed once, failed once)", cases,
                runs -> runs.stream().map(CaseSections::passed).distinct().count() > 1, run -> !passed(run));
        section(report, "Missed every time", cases,
                runs -> runs.stream().noneMatch(CaseSections::passed)
                        && runs.stream().noneMatch(CaseSections::broke),
                run -> !passed(run));
        retries(report, cases);
    }

    /** Listed even when the second reply was fine, so that a growing number gets noticed. */
    private static void retries(StringBuilder report, List<List<RunResult>> cases) {
        var retried = cases.stream().flatMap(List::stream).filter(RunResult::retried).map(RunResult::id).toList();
        if (!retried.isEmpty()) {
            report.append("\n## Unreadable replies asked again (").append(retried.size()).append(")\n- ")
                .append(String.join("\n- ", retried)).append('\n');
        }
    }

    private static boolean broke(RunResult run) {
        return !run.hardFailures().isEmpty();
    }

    private static boolean passed(RunResult run) {
        return !broke(run) && !Boolean.FALSE.equals(run.retrieved()) && !Boolean.FALSE.equals(run.facts())
                && (run.verdict() == null || run.verdict().passes());
    }

    private static void section(StringBuilder report, String title, List<List<RunResult>> cases,
            Predicate<List<RunResult>> wanted, Predicate<RunResult> shown) {
        var found = cases.stream().filter(wanted).toList();
        if (found.isEmpty()) {
            return;
        }
        report.append("\n## ").append(title).append(" (").append(found.size()).append(")\n");
        found.forEach(runs -> runs.stream()
            .filter(shown)
            .findFirst()
            .ifPresent(run -> CaseEntry.append(report, run)));
    }
}
