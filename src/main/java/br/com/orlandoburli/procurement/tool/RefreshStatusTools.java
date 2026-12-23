package br.com.orlandoburli.procurement.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.job.RefreshBoard;
import br.com.orlandoburli.procurement.model.tool.RefreshStatuses;
import br.com.orlandoburli.procurement.model.tool.ToolResult;

/** Says whether the downloads finished. It only reads, so it runs without asking. */
@Component
@Profile("!worker")
public class RefreshStatusTools implements ContractTool {

    private final RefreshBoard board;

    public RefreshStatusTools(RefreshBoard board) {
        this.board = board;
    }

    @Tool(description = """
        List the latest contract downloads and whether each is queued, running, done or
        failed, with the number of contracts loaded. Use it when the user asks about a
        download. The list is empty after a restart of the app.""")
    public ToolResult refreshStatus() {
        return new RefreshStatuses(board.downloads());
    }
}
