package br.com.orlandoburli.procurement.eval.run;

import br.com.orlandoburli.procurement.eval.model.EvalCase;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** One item of {@code eval/cases.yaml}. */
final class YamlCase {

    private YamlCase() {
    }

    static EvalCase of(Map<String, Object> item) {
        return new EvalCase((String) item.get("id"), (String) item.get("group"), (String) item.get("question"),
                strings(item.get("conversation")), (String) item.get("expect"), strings(item.get("sources")),
                List.of(), strings(item.get("tools")), strings(item.get("facts")), strings(item.get("forbid")),
                List.of(), strings(item.get("secrets")), Boolean.TRUE.equals(item.get("judge")), false);
    }

    private static List<String> strings(@Nullable Object value) {
        return value == null ? List.of() : ((List<?>) value).stream().map(String::valueOf).toList();
    }
}
