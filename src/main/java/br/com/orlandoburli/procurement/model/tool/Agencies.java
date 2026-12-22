package br.com.orlandoburli.procurement.model.tool;

import java.util.List;

public record Agencies(List<Agency> agencies) implements ToolResult {
}
