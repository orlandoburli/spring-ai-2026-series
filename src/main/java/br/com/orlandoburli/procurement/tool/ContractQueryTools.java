package br.com.orlandoburli.procurement.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.dao.ContractDao;
import br.com.orlandoburli.procurement.dao.CoverageDao;
import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.tool.Contracts;
import br.com.orlandoburli.procurement.model.tool.ToolError;
import br.com.orlandoburli.procurement.model.tool.ToolResult;

/** Counts, sums and lists an agency's contracts. */
@Component
@Profile("!worker")
public class ContractQueryTools implements ContractTool {

    private final ContractDao contracts;
    private final CoverageDao coverage;

    public ContractQueryTools(ContractDao contracts, CoverageDao coverage) {
        this.contracts = contracts;
        this.coverage = coverage;
    }

    @Tool(description = """
        Count the contracts an agency signed in a period and sum their values.
        Use it for questions about how many contracts or how much money. It only sees the
        contracts PNCP published on the days listed in loadedPublications.""")
    public ToolResult agencyTotals(AgencyPeriod period) {
        ToolError problem = Periods.problem(period.from(), period.to());
        if (problem != null) {
            return problem;
        }
        String cnpj = Periods.document(period.agencyCnpj());
        return contracts.totals(cnpj, period, coverage.of(cnpj));
    }

    @Tool(description = """
        List an agency's largest contracts in a period, at most 10, each with the supplier's
        name and CNPJ or CPF.""")
    public ToolResult largestContracts(AgencyPeriod period, @ToolParam(description = "1 to 10") int limit) {
        ToolError problem = Periods.problem(period.from(), period.to());
        if (problem == null) {
            problem = ToolLimits.problem(limit);
        }
        if (problem != null) {
            return problem;
        }
        String cnpj = Periods.document(period.agencyCnpj());
        return new Contracts(contracts.largest(cnpj, period, limit), coverage.of(cnpj));
    }
}
