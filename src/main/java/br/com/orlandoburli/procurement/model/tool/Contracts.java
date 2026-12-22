package br.com.orlandoburli.procurement.model.tool;

import java.util.List;

public record Contracts(List<ContractSummary> contracts, List<String> loadedPublications) implements ToolResult {
}
