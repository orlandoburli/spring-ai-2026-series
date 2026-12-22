package br.com.orlandoburli.procurement.tool;

import java.time.LocalDate;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.dao.CoverageDao;
import br.com.orlandoburli.procurement.dao.SupplierDao;
import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.tool.SupplierComparison;
import br.com.orlandoburli.procurement.model.tool.Suppliers;
import br.com.orlandoburli.procurement.model.tool.ToolError;
import br.com.orlandoburli.procurement.model.tool.ToolResult;

/** Ranks and compares suppliers. */
@Component
@Profile("!worker")
public class SupplierTools implements ContractTool {

    private final SupplierDao suppliers;
    private final CoverageDao coverage;

    public SupplierTools(SupplierDao suppliers, CoverageDao coverage) {
        this.suppliers = suppliers;
        this.coverage = coverage;
    }

    @Tool(description = """
        Rank an agency's suppliers by the total value of the contracts signed in a period,
        at most 10. Use it for questions about the biggest or main suppliers: a supplier
        with many small contracts can rank above the one with the largest contract.""")
    public ToolResult topSuppliers(AgencyPeriod period, @ToolParam(description = "1 to 10") int limit) {
        ToolError problem = Periods.problem(period.from(), period.to());
        if (problem == null) {
            problem = ToolLimits.problem(limit);
        }
        if (problem != null) {
            return problem;
        }
        String cnpj = Periods.document(period.agencyCnpj());
        return new Suppliers(suppliers.ranking(cnpj, period, limit), coverage.of(cnpj));
    }

    @Tool(description = """
        Compare two suppliers: number of contracts, total value and agencies served.
        Take their CNPJ or CPF from topSuppliers.""")
    public ToolResult compareSuppliers(@ToolParam(description = "CNPJ or CPF of the first supplier") String taxIdA,
            @ToolParam(description = "CNPJ or CPF of the second supplier") String taxIdB, LocalDate from, LocalDate to) {
        ToolError problem = Periods.problem(from, to);
        if (problem != null) {
            return problem;
        }
        return new SupplierComparison(suppliers.profile(Periods.document(taxIdA), from, to),
                suppliers.profile(Periods.document(taxIdB), from, to), coverage.of(""));
    }
}
