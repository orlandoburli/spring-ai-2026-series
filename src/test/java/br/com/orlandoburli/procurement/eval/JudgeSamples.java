package br.com.orlandoburli.procurement.eval;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import org.springframework.ai.document.Document;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.yaml.snakeyaml.Yaml;

/** The judged answers of a run, written to label by hand in {@code eval/judge-labels.yaml}. */
final class JudgeSamples {

    private final Map<String, Map<String, Object>> samples = new ConcurrentSkipListMap<>();

    void add(String id, EvaluationRequest request) {
        Map<String, Object> sample = new LinkedHashMap<>();
        sample.put("id", id);
        sample.put("question", request.getUserText());
        sample.put("evidence", request.getDataList().stream().map(Document::getText).toList());
        sample.put("answer", request.getResponseContent());
        samples.putIfAbsent(id, sample);
    }

    void write(Path file) throws IOException {
        Files.writeString(file, new Yaml().dump(List.copyOf(samples.values())));
    }
}
