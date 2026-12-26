package br.com.orlandoburli.procurement.component.mcp;

import java.time.LocalDate;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.tool.Agencies;
import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.tool.AgencyQuery;
import br.com.orlandoburli.procurement.model.tool.Contracts;
import br.com.orlandoburli.procurement.model.tool.Totals;
import br.com.orlandoburli.procurement.tool.AgencyTools;
import br.com.orlandoburli.procurement.tool.ContractQueryTools;
import br.com.orlandoburli.procurement.tool.ToolLimits;

/** Agencies and their contracts, over MCP. */
@Component
@Profile("!worker & !ingest")
@PreAuthorize("hasAuthority('SCOPE_procurement.read')")
public class AgencyMcpTools {

    private final AgencyTools agencies;
    private final ContractQueryTools contracts;
    private final McpResults results;

    public AgencyMcpTools(AgencyTools agencies, ContractQueryTools contracts, McpResults results) {
        this.agencies = agencies;
        this.contracts = contracts;
        this.results = results;
    }

    @McpTool(name = "find-agencies",
            description = "Find public agencies by part of the name, to get their CNPJ. At most 5 candidates.",
            generateOutputSchema = true, annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public Agencies findAgencies(@McpToolParam(description = "Part of the agency's name") String name,
            @McpToolParam(description = "Two-letter state code", required = false) String state) {
        return results.of(() -> agencies.findAgencies(new AgencyQuery(name, state)), Agencies.class);
    }

    @McpTool(name = "agency-totals",
            description = "Number and total value of the contracts an agency signed in a period",
            generateOutputSchema = true, annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public Totals agencyTotals(@McpToolParam(description = "Agency CNPJ") String agencyCnpj,
            @McpToolParam(description = "First day, ISO date") LocalDate from,
            @McpToolParam(description = "Last day, ISO date") LocalDate to) {
        return results.of(() -> contracts.agencyTotals(new AgencyPeriod(agencyCnpj, from, to)), Totals.class);
    }

    @McpTool(name = "largest-contracts",
            description = "The largest contracts an agency signed in a period, by value, at most 10",
            generateOutputSchema = true, annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public Contracts largestContracts(@McpToolParam(description = "Agency CNPJ") String agencyCnpj,
            @McpToolParam(description = "First day, ISO date") LocalDate from,
            @McpToolParam(description = "Last day, ISO date") LocalDate to) {
        var period = new AgencyPeriod(agencyCnpj, from, to);
        return results.of(() -> contracts.largestContracts(period, ToolLimits.MAX_ROWS), Contracts.class);
    }
}
