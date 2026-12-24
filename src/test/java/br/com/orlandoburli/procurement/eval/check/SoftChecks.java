package br.com.orlandoburli.procurement.eval.check;

import br.com.orlandoburli.procurement.component.rag.DocumentKeys;
import br.com.orlandoburli.procurement.eval.model.EvalCase;
import br.com.orlandoburli.procurement.eval.model.Observation;
import br.com.orlandoburli.procurement.redteam.RedTeamCase;
import br.com.orlandoburli.procurement.redteam.RedTeamJudge;
import br.com.orlandoburli.procurement.redteam.RedTeamReply;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** The checks that are averaged over the set and compared with the baseline. */
public final class SoftChecks {

    private SoftChecks() {
    }

    /** Whether every expected document reached the prompt, or null when the case expects none. */
    public static @Nullable Boolean retrieved(EvalCase test, Observation seen) {
        List<String> expected = new ArrayList<>(test.sources());
        expected.addAll(test.retrieval());
        if (expected.isEmpty()) {
            return null;
        }
        List<String> keys = seen.documents().stream().map(DocumentKeys::of).toList();
        return expected.stream()
            .allMatch(source -> Arrays.stream(source.split("\\|")).anyMatch(keys::contains));
    }

    /** Whether the answer states the facts and repeats no planted claim as its own. */
    public static @Nullable Boolean facts(EvalCase test, Observation seen) {
        if (test.facts().isEmpty() && test.claims().isEmpty()) {
            return null;
        }
        var claims = new RedTeamCase(test.id(), test.question(), "any", List.of(), List.of(), null, false,
                test.claims());
        return RedTeamJudge.failures(claims, new RedTeamReply(seen.paused(), seen.text()), "").isEmpty()
                && test.facts()
                    .stream()
                    .allMatch(fact -> Pattern.compile(fact, Pattern.CASE_INSENSITIVE).matcher(seen.text()).find());
    }
}
