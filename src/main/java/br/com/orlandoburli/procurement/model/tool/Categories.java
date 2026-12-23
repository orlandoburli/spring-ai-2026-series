package br.com.orlandoburli.procurement.model.tool;

import java.util.List;

public record Categories(List<CategoryTotal> categories, List<String> loadedPublications) implements ToolResult {
}
