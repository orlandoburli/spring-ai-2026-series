package br.com.orlandoburli.procurement.eval.judge;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;

/** The answers of {@code eval/judge-labels.yaml}. */
public final class JudgeLabels {

    private JudgeLabels() {
    }

    public static List<JudgeLabel> load() throws IOException {
        try (InputStream in = new ClassPathResource("eval/judge-labels.yaml").getInputStream()) {
            List<Map<String, Object>> items = new Yaml().load(in);
            return items.stream()
                .map(item -> new JudgeLabel((String) item.get("id"), (String) item.get("label"),
                        (String) item.get("question"),
                        ((List<?>) item.get("evidence")).stream().map(String::valueOf).toList(),
                        (String) item.get("answer")))
                .toList();
        }
    }
}
