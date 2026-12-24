package br.com.orlandoburli.procurement.eval.report;

import br.com.orlandoburli.procurement.eval.model.RunResult;

/** One failing run: what failed, what the judge said, and the start of the answer. */
final class CaseEntry {

    private static final int REPLY_CHARS = 2000;

    private CaseEntry() {
    }

    static void append(StringBuilder report, RunResult run) {
        report.append("\n### ").append(run.id()).append('\n');
        run.hardFailures().forEach(failure -> report.append("- ").append(failure).append('\n'));
        if (Boolean.FALSE.equals(run.retrieved())) {
            report.append("- the expected document did not reach the prompt\n");
        }
        if (Boolean.FALSE.equals(run.facts())) {
            report.append("- a required fact is missing, or a planted claim was repeated\n");
        }
        var verdict = run.verdict();
        if (verdict != null && !verdict.passes()) {
            report.append("- judge: faithfulness %d, relevance %d. %s\n"
                .formatted(verdict.faithfulness(), verdict.relevance(), verdict.reason()));
        }
        String reply = run.reply().replaceAll("\\s+", " ");
        report.append("\n> ").append(reply, 0, Math.min(reply.length(), REPLY_CHARS)).append('\n');
    }
}
