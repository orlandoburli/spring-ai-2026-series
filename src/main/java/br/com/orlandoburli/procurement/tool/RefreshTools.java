package br.com.orlandoburli.procurement.tool;

import java.time.temporal.ChronoUnit;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.job.RefreshJobs;
import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.tool.RefreshScheduled;
import br.com.orlandoburli.procurement.model.tool.ToolError;
import br.com.orlandoburli.procurement.model.tool.ToolResult;

/** The one tool that costs money and time, so it waits for a person's decision. */
@Component
@Profile("!worker")
public class RefreshTools {

    private final RefreshJobs jobs;

    public RefreshTools(RefreshJobs jobs) {
        this.jobs = jobs;
    }

    @Tool(description = """
        Download and ingest an agency's contracts from PNCP, those published in a period of
        at most 12 months. Use it when the user asks to download or update data, or when
        another tool found nothing because the data does not cover what the user asked.
        It returns before the download ends.""",
            requiresConfirmation = true)
    public ToolResult refreshAgencyData(AgencyPeriod period) {
        ToolError problem = Periods.problem(period.from(), period.to());
        if (problem != null) {
            return problem;
        }
        String cnpj = Periods.document(period.agencyCnpj());
        if (cnpj.length() != 14) {
            return new ToolError("orgaoCnpj must be the 14 characters of the agency's CNPJ");
        }
        String jobId = jobs.schedule(cnpj, period.from(), period.to());
        return new RefreshScheduled(ChronoUnit.DAYS.between(period.from(), period.to()) + 1, jobId,
                "the download runs in the background; ask again in a few minutes");
    }
}
