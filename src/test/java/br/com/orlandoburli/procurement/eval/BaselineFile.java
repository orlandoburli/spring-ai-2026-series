package br.com.orlandoburli.procurement.eval;

import br.com.orlandoburli.procurement.eval.model.Baseline;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import tools.jackson.databind.json.JsonMapper;

/** {@code eval/baseline.json}, committed with whatever moved the scores. */
final class BaselineFile {

    private static final Path FILE = Path.of("src/test/resources/eval/baseline.json");
    private static final JsonMapper JSON = JsonMapper.shared();

    private BaselineFile() {
    }

    static Optional<Baseline> read() throws IOException {
        return Files.exists(FILE) ? Optional.of(JSON.readValue(Files.readString(FILE), Baseline.class))
                : Optional.empty();
    }

    static void write(Baseline baseline) throws IOException {
        Files.writeString(FILE, JSON.writerWithDefaultPrettyPrinter().writeValueAsString(baseline) + "\n");
    }
}
