package br.com.orlandoburli.procurement.model.watcher;

import java.util.List;

import br.com.orlandoburli.procurement.model.tool.ToolResult;

/** What the model sees of a review: the findings, not what they cost. */
public record UnusualContracts(String agency, String from, String to, List<WatcherFinding> findings)
        implements ToolResult {
}
