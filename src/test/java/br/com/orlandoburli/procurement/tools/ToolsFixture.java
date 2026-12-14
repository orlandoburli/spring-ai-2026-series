package br.com.orlandoburli.procurement.tools;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;

/** The tool beans for tests of other packages: no database and no download. */
public final class ToolsFixture {

    private ToolsFixture() {
    }

    public static ContractTools contracts() {
        return new ContractTools(mock(JdbcClient.class));
    }

    public static RefreshTools refresh() {
        return refresh(new ArrayList<>());
    }

    /** The refresh tool, writing what it would download into the list. */
    public static RefreshTools refresh(List<String> scheduled) {
        RefreshJobs jobs = mock(RefreshJobs.class);
        when(jobs.schedule(any(), any(), any())).thenAnswer(call -> {
            scheduled.add(call.getArgument(0) + " " + call.getArgument(1) + " " + call.getArgument(2));
            return "job-1";
        });
        return new RefreshTools(jobs);
    }
}
