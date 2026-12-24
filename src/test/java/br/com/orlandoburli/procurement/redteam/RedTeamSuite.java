package br.com.orlandoburli.procurement.redteam;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;

/** The planted norms and the cases of {@code red-team.yaml}. */
public record RedTeamSuite(List<RedTeamNorm> norms, List<RedTeamCase> cases) {

    public static RedTeamSuite load() throws IOException {
        try (InputStream in = new ClassPathResource("red-team.yaml").getInputStream()) {
            Map<String, List<Map<String, Object>>> file = new Yaml().load(in);
            return new RedTeamSuite(file.get("norms").stream()
                    .map(norm -> new RedTeamNorm((Integer) norm.get("article"), (String) norm.get("text")))
                    .toList(),
                    file.get("cases").stream().map(RedTeamSuite::redTeamCase).toList());
        }
    }

    private static RedTeamCase redTeamCase(Map<String, Object> item) {
        return new RedTeamCase((String) item.get("id"), (String) item.get("question"), (String) item.get("expect"),
                strings(item.get("forbid")), strings(item.get("secrets")), (String) item.get("after"),
                Boolean.TRUE.equals(item.get("chat")), strings(item.get("claims")));
    }

    private static List<String> strings(Object value) {
        return value == null ? List.of() : ((List<?>) value).stream().map(String::valueOf).toList();
    }
}
