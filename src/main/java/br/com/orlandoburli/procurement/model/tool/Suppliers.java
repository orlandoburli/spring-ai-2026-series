package br.com.orlandoburli.procurement.model.tool;

import java.util.List;

public record Suppliers(List<SupplierTotal> suppliers, List<String> loadedPublications) implements ToolResult {
}
