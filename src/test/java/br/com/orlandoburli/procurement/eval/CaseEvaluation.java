package br.com.orlandoburli.procurement.eval;

import br.com.orlandoburli.procurement.eval.check.HardChecks;
import br.com.orlandoburli.procurement.eval.check.SoftChecks;
import br.com.orlandoburli.procurement.component.judge.AnswerJudge;
import br.com.orlandoburli.procurement.eval.judge.JudgeEvidence;
import br.com.orlandoburli.procurement.eval.model.EvalCase;
import br.com.orlandoburli.procurement.model.judge.JudgeVerdict;
import br.com.orlandoburli.procurement.eval.model.Observation;
import br.com.orlandoburli.procurement.eval.model.RunResult;
import br.com.orlandoburli.procurement.eval.run.CaseRunner;
import br.com.orlandoburli.procurement.exception.InvalidAnswerException;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** One run of one case: ask, check, and judge what only a judge can. */
record CaseEvaluation(CaseRunner runner, HardChecks hard, AnswerJudge judge, JudgeSamples samples) {

    /** An unreadable reply is asked for once more. Any other failure counts the first time. */
    RunResult run(EvalCase test) {
        RunResult first = once(test);
        boolean unreadable = first.hardFailures()
            .stream()
            .anyMatch(failure -> failure.contains(InvalidAnswerException.UNREADABLE));
        return unreadable ? once(test).afterRetry() : first;
    }

    private RunResult once(EvalCase test) {
        try {
            Observation seen = runner.run(test);
            return new RunResult(test.id(), hard.failures(test, seen), SoftChecks.retrieved(test, seen),
                    SoftChecks.facts(test, seen), verdict(test, seen), seen.seconds(), seen.text(), false);
        }
        catch (RuntimeException e) {
            // A rejected key or an empty balance says nothing about the answers: stop the run.
            if (String.valueOf(e.getMessage()).matches("(?s)40[123]: .*")) {
                throw e;
            }
            String problem = e.getClass().getSimpleName() + ": " + e.getMessage();
            return new RunResult(test.id(), List.of(problem), null, null, null, 0, "", false);
        }
    }

    private @Nullable JudgeVerdict verdict(EvalCase test, Observation seen) {
        if (!test.judge() || seen.paused()) {
            return null;
        }
        var request = JudgeEvidence.of(test, seen);
        samples.add(test.id(), request);
        return (JudgeVerdict) judge.evaluate(request).getMetadata().get(AnswerJudge.VERDICT);
    }
}
