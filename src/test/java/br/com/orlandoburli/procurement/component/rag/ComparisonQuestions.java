package br.com.orlandoburli.procurement.component.rag;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;

/** The questions of {@code retrieval-questions.yaml}. */
public final class ComparisonQuestions {

    private ComparisonQuestions() {
    }

    public static List<ComparisonQuestion> load() throws IOException {
        try (InputStream in = new ClassPathResource("retrieval-questions.yaml").getInputStream()) {
            List<Map<String, Object>> items = new Yaml().load(in);
            return items.stream().map(item -> new ComparisonQuestion((String) item.get("kind"),
                    (String) item.get("question"), strings(item.get("expected")))).toList();
        }
    }

    private static List<String> strings(Object value) {
        return ((List<?>) value).stream().map(String::valueOf).toList();
    }
}
