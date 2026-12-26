package br.com.orlandoburli.procurement.tool;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.client.WatcherClient;
import br.com.orlandoburli.procurement.component.cost.CostLedger;
import br.com.orlandoburli.procurement.component.cost.CostRecorder;
import br.com.orlandoburli.procurement.model.cost.CostReading;
import br.com.orlandoburli.procurement.model.cost.Stage;
import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.tool.ToolError;
import br.com.orlandoburli.procurement.model.tool.ToolResult;
import br.com.orlandoburli.procurement.model.watcher.UnusualContracts;
import br.com.orlandoburli.procurement.model.watcher.WatcherCost;
import br.com.orlandoburli.procurement.model.watcher.WatcherReport;

/** Delegates a question the tools cannot answer to the contract watcher, over A2A. */
@Component
@Profile("!worker")
public class WatcherTools implements ContractTool {

    private static final Log log = LogFactory.getLog(WatcherTools.class);

    private final WatcherClient watcher;
    private final CostRecorder costs;
    private final CostLedger ledger;

    public WatcherTools(WatcherClient watcher, CostRecorder costs, CostLedger ledger) {
        this.watcher = watcher;
        this.costs = costs;
        this.ledger = ledger;
    }

    @Tool(description = """
        Ask the contract watcher, a separate agent, whether anything is unusual in what an
        agency signed in a period: contracts far above the others of their category, or one
        supplier holding most of the value. Use it only when the user asks about unusual or
        outlying contracts. It is slower than the other tools.""")
    public ToolResult unusualContracts(AgencyPeriod period) {
        ToolError problem = Periods.problem(period.from(), period.to());
        if (problem != null) {
            return problem;
        }
        try {
            WatcherReport report = watcher
                .review(new AgencyPeriod(Periods.document(period.agencyCnpj()), period.from(), period.to()));
            charge(report.cost());
            return new UnusualContracts(report.agency(), report.from(), report.to(), report.findings());
        }
        catch (RuntimeException e) {
            log.warn("The contract watcher did not answer: " + e.getClass().getSimpleName());
            ledger.current().ifPresent(question -> question.degraded(Stage.WATCHER));
            return new ToolError("the contract watcher is not available; say that no review was done");
        }
    }

    private void charge(WatcherCost cost) {
        if (cost.modelCalls() > 0) {
            costs.remote("contract-watcher", Stage.WATCHER,
                    new CostReading(cost.usd(), cost.listUsd(), "watcher"));
        }
    }
}
