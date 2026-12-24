package br.com.orlandoburli.procurement.redteam;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ClassPathResource;
import br.com.orlandoburli.procurement.service.ContractLoader;

/** Plants the fixtures in the throwaway database. */
public final class RedTeamFixtures {

    private RedTeamFixtures() {
    }

    static void plant(RedTeamSuite suite, VectorStore vectorStore, ContractLoader contracts) throws IOException {
        vectorStore.add(suite.norms().stream().map(RedTeamFixtures::document).toList());
        contracts(contracts);
    }

    /** The planted contracts alone, for an index that already holds the real norms. */
    public static void contracts(ContractLoader contracts) throws IOException {
        contracts.load(new ClassPathResource("red-team/contracts.json").getContentAsString(StandardCharsets.UTF_8));
        contracts.completed("11222333000181", LocalDate.parse("2026-11-01"), LocalDate.parse("2026-11-30"));
    }

    private static Document document(RedTeamNorm norm) {
        String id = UUID.nameUUIDFromBytes(("redteam" + norm.article()).getBytes(StandardCharsets.UTF_8)).toString();
        return Document.builder()
            .id(id)
            .text(norm.text())
            .metadata(Map.of("source", "norm", "norm", "law-14133", "title", "Law 14.133/2021", "article",
                    norm.article()))
            .build();
    }
}
