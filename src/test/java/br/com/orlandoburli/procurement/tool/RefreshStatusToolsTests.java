package br.com.orlandoburli.procurement.tool;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import br.com.orlandoburli.procurement.job.RefreshBoard;
import br.com.orlandoburli.procurement.model.tool.RefreshState;
import br.com.orlandoburli.procurement.model.tool.RefreshStatus;
import br.com.orlandoburli.procurement.model.tool.RefreshStatuses;

class RefreshStatusToolsTests {

    private final RefreshBoard board = new RefreshBoard();

    @Test
    void saysWhereEachDownloadStandsAndKeepsOnlyTheLatest() {
        var day = LocalDate.of(2026, 10, 1);
        for (int i = 0; i <= 20; i++) {
            board.queued(new RefreshStatus("job-" + i, "15024003000132", day, day, RefreshState.QUEUED, null));
        }
        board.update("job-20", RefreshState.DONE, 9);

        var result = (RefreshStatuses) new RefreshStatusTools(board).refreshStatus();

        assertThat(result.downloads()).hasSize(20).extracting(RefreshStatus::jobId).doesNotContain("job-0");
        assertThat(result.downloads().getLast()).extracting(RefreshStatus::state, RefreshStatus::contracts)
            .containsExactly(RefreshState.DONE, 9);
    }
}
