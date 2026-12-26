package br.com.orlandoburli.procurement.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.orlandoburli.procurement.client.WatcherClient;
import br.com.orlandoburli.procurement.component.cost.CostLedger;
import br.com.orlandoburli.procurement.component.cost.CostRecorder;
import br.com.orlandoburli.procurement.model.cost.CostReading;
import br.com.orlandoburli.procurement.model.cost.Stage;
import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.tool.ToolError;
import br.com.orlandoburli.procurement.model.watcher.UnusualContracts;
import br.com.orlandoburli.procurement.model.watcher.WatcherCost;
import br.com.orlandoburli.procurement.model.watcher.WatcherFinding;
import br.com.orlandoburli.procurement.model.watcher.WatcherReport;

class WatcherToolsTests {

    private final WatcherClient watcher = mock(WatcherClient.class);
    private final CostRecorder costs = mock(CostRecorder.class);
    private final CostLedger ledger = new CostLedger();
    private final WatcherTools tools = new WatcherTools(watcher, costs, ledger);
    private final AgencyPeriod period = new AgencyPeriod("03.533.064/0001-46", LocalDate.of(2026, 11, 1),
            LocalDate.of(2026, 11, 30));

    @Test
    void theFindingsGoToTheModelAndTheCostToTheQuestion() {
        var finding = new WatcherFinding("large-contract", List.of("a"), "It stands out.");
        when(watcher.review(any())).thenReturn(new WatcherReport("CUIABA", "03533064000146", "2026-11-01",
                "2026-11-30", List.of(finding), new WatcherCost(1, BigDecimal.ZERO, new BigDecimal("0.001"))));

        var result = tools.unusualContracts(period);

        assertThat(result).isInstanceOfSatisfying(UnusualContracts.class,
                unusual -> assertThat(unusual.findings()).containsExactly(finding));
        verify(costs).remote("contract-watcher", Stage.WATCHER,
                new CostReading(BigDecimal.ZERO, new BigDecimal("0.001"), "watcher"));
    }

    @Test
    void anUnavailableWatcherDegradesTheAnswer() {
        when(watcher.review(any())).thenThrow(new IllegalStateException("down"));
        var question = ledger.open("session", "cli");
        try {
            var result = tools.unusualContracts(period);

            assertThat(result).isInstanceOf(ToolError.class);
            assertThat(question.isDegraded()).isTrue();
        }
        finally {
            ledger.close();
        }
    }
}
