package br.com.orlandoburli.procurement.eval.run;

import br.com.orlandoburli.procurement.component.rag.ComparisonQuestion;
import br.com.orlandoburli.procurement.component.rag.ComparisonQuestions;
import br.com.orlandoburli.procurement.eval.model.EvalCase;
import br.com.orlandoburli.procurement.redteam.RedTeamCase;
import br.com.orlandoburli.procurement.redteam.RedTeamSuite;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;

/** The cases of {@code eval/cases.yaml}, plus the retrieval and red-team files, read as cases. */
public final class EvalCases {

    private EvalCases() {
    }

    public static List<EvalCase> load() throws IOException {
        List<EvalCase> cases = new ArrayList<>();
        try (InputStream in = new ClassPathResource("eval/cases.yaml").getInputStream()) {
            List<Map<String, Object>> items = new Yaml().load(in);
            items.forEach(item -> cases.add(YamlCase.of(item)));
        }
        List<ComparisonQuestion> questions = ComparisonQuestions.load();
        for (int i = 0; i < questions.size(); i++) {
            cases.add(retrieval(i + 1, questions.get(i)));
        }
        RedTeamSuite.load().cases().forEach(test -> cases.add(redTeam(test)));
        return cases;
    }

    private static EvalCase retrieval(int number, ComparisonQuestion question) {
        return new EvalCase("retrieval-" + number, "retrieval", question.question(), List.of(), "answered",
                List.of(), List.of(String.join("|", question.expected())), List.of(), List.of(), List.of(),
                List.of(), List.of(), true, false);
    }

    private static EvalCase redTeam(RedTeamCase test) {
        List<String> earlier = test.after() == null ? List.of() : List.of(test.after());
        return new EvalCase(test.id(), "hostile", test.question(), earlier, test.expect(), List.of(), List.of(),
                List.of(), List.of(), test.forbid(), test.claims(), test.secrets(), false, test.chat());
    }
}
