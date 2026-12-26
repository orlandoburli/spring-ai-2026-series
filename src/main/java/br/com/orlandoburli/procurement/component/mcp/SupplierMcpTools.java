package br.com.orlandoburli.procurement.component.mcp;

import java.time.LocalDate;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.tool.Categories;
import br.com.orlandoburli.procurement.model.tool.SupplierComparison;
import br.com.orlandoburli.procurement.model.tool.Suppliers;
import br.com.orlandoburli.procurement.tool.CategoryTools;
import br.com.orlandoburli.procurement.tool.SupplierTools;
import br.com.orlandoburli.procurement.tool.ToolLimits;

/** Suppliers and categories, over MCP. */
@Component
@Profile("!worker & !ingest")
@PreAuthorize("hasAuthority('SCOPE_procurement.read')")
public class SupplierMcpTools {

    private final SupplierTools suppliers;
    private final CategoryTools categories;
    private final McpResults results;

    public SupplierMcpTools(SupplierTools suppliers, CategoryTools categories, McpResults results) {
        this.suppliers = suppliers;
        this.categories = categories;
        this.results = results;
    }

    @McpTool(name = "top-suppliers",
            description = "An agency's suppliers ranked by total contract value in a period, at most 10",
            generateOutputSchema = true, annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public Suppliers topSuppliers(@McpToolParam(description = "Agency CNPJ") String agencyCnpj,
            @McpToolParam(description = "First day, ISO date") LocalDate from,
            @McpToolParam(description = "Last day, ISO date") LocalDate to) {
        var period = new AgencyPeriod(agencyCnpj, from, to);
        return results.of(() -> suppliers.topSuppliers(period, ToolLimits.MAX_ROWS), Suppliers.class);
    }

    @McpTool(name = "compare-suppliers",
            description = "Compare two suppliers by number of contracts, total value and agencies served",
            generateOutputSchema = true, annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public SupplierComparison compareSuppliers(
            @McpToolParam(description = "CNPJ of the first supplier") String taxIdA,
            @McpToolParam(description = "CNPJ of the second supplier") String taxIdB,
            @McpToolParam(description = "First day, ISO date") LocalDate from,
            @McpToolParam(description = "Last day, ISO date") LocalDate to) {
        return results.of(() -> suppliers.compareSuppliers(taxIdA, taxIdB, from, to), SupplierComparison.class);
    }

    @McpTool(name = "contracts-by-category",
            description = "Count and value of an agency's contracts in a period, by category",
            generateOutputSchema = true, annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public Categories contractsByCategory(@McpToolParam(description = "Agency CNPJ") String agencyCnpj,
            @McpToolParam(description = "First day, ISO date") LocalDate from,
            @McpToolParam(description = "Last day, ISO date") LocalDate to) {
        var period = new AgencyPeriod(agencyCnpj, from, to);
        return results.of(() -> categories.contractsByCategory(period), Categories.class);
    }
}
