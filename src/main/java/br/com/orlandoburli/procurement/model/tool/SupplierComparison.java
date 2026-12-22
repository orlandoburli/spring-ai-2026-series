package br.com.orlandoburli.procurement.model.tool;

import java.util.List;

public record SupplierComparison(SupplierProfile a, SupplierProfile b, List<String> loadedPublications) implements ToolResult {
}
