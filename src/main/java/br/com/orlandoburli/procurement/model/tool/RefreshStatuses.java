package br.com.orlandoburli.procurement.model.tool;

import java.util.List;

public record RefreshStatuses(List<RefreshStatus> downloads) implements ToolResult {
}
