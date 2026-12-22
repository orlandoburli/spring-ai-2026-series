package br.com.orlandoburli.procurement.model.tool;

public record RefreshScheduled(long days, String jobId, String warning) implements ToolResult {
}
