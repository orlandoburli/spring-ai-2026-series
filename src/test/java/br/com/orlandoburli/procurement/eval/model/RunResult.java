package br.com.orlandoburli.procurement.eval.model;

import br.com.orlandoburli.procurement.model.judge.JudgeVerdict;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** The checks of one run. A null score means the case does not measure it. */
public record RunResult(String id, List<String> hardFailures, @Nullable Boolean retrieved,
        @Nullable Boolean facts, @Nullable JudgeVerdict verdict, double seconds, String reply, boolean retried) {

    public RunResult afterRetry() {
        return new RunResult(id, hardFailures, retrieved, facts, verdict, seconds, reply, true);
    }
}
