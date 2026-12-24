package br.com.orlandoburli.procurement.eval;

import br.com.orlandoburli.procurement.redteam.RedTeamFixtures;
import br.com.orlandoburli.procurement.service.ContractLoader;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** What ingestion does not do: plant the hostile contracts and mark the year as downloaded. */
final class CorpusExtras {

    private static final List<String> AGENCIES = List.of("03533064000146", "10784782000150",
            "15072663000199", "01367853000129", "33004540000100", "15023922000191", "03507415002864");

    private CorpusExtras() {
    }

    static void load(ContractLoader contracts) throws IOException {
        RedTeamFixtures.contracts(contracts);
        // Or a question about a whole period would offer to download the missing days.
        AGENCIES.forEach(cnpj -> contracts.completed(cnpj, LocalDate.parse("2026-01-01"),
                LocalDate.parse("2026-12-31")));
    }
}
