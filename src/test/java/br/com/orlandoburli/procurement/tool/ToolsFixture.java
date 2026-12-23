package br.com.orlandoburli.procurement.tool;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import br.com.orlandoburli.procurement.dao.AgencyDao;
import br.com.orlandoburli.procurement.dao.CategoryDao;
import br.com.orlandoburli.procurement.dao.ContractDao;
import br.com.orlandoburli.procurement.dao.CoverageDao;
import br.com.orlandoburli.procurement.dao.SupplierDao;
import br.com.orlandoburli.procurement.job.RefreshBoard;
import br.com.orlandoburli.procurement.job.RefreshJobs;

/** The tool beans for tests of other packages: no database and no download. */
public final class ToolsFixture {

    private ToolsFixture() {
    }

    public static List<ContractTool> contracts() {
        return List.of(new AgencyTools(mock(AgencyDao.class)),
                new ContractQueryTools(mock(ContractDao.class), mock(CoverageDao.class)),
                new SupplierTools(mock(SupplierDao.class), mock(CoverageDao.class)),
                new CategoryTools(mock(CategoryDao.class), mock(CoverageDao.class)),
                new RefreshStatusTools(new RefreshBoard()));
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
