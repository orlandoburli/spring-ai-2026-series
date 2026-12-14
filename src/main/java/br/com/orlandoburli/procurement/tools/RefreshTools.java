package br.com.orlandoburli.procurement.tools;

import java.time.temporal.ChronoUnit;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.tools.ContractTools.Period;

/** The one tool that costs money and time, so it waits for a person's decision. */
@Component
@Profile("!worker")
public class RefreshTools {

    record RefreshScheduled(long dias, String jobId, String aviso) implements ToolResult {
    }

    private final RefreshJobs jobs;

    RefreshTools(RefreshJobs jobs) {
        this.jobs = jobs;
    }

    @Tool(description = """
        Download and ingest an agency's contracts from PNCP, those published in a period of
        at most 12 months. Use it when the user asks to download or update data, or when
        another tool found nothing because the data does not cover what the user asked.
        It returns before the download ends.""",
            requiresConfirmation = true)
    ToolResult atualizarDadosDoOrgao(Period period) {
        ToolError problem = Periods.problem(period.de(), period.ate());
        if (problem != null) {
            return problem;
        }
        String cnpj = Periods.document(period.orgaoCnpj());
        if (cnpj.length() != 14) {
            return new ToolError("orgaoCnpj must be the 14 characters of the agency's CNPJ");
        }
        String jobId = jobs.schedule(cnpj, period.de(), period.ate());
        return new RefreshScheduled(ChronoUnit.DAYS.between(period.de(), period.ate()) + 1, jobId,
                "the download runs in the background; ask again in a few minutes");
    }
}
