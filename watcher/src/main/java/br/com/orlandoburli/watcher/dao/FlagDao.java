package br.com.orlandoburli.watcher.dao;

import java.sql.Types;

import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.com.orlandoburli.watcher.model.ReviewReport;

/** The watcher's own table. It has no access path to the assistant's. */
@Repository
public class FlagDao {

    private final JdbcClient jdbc;

    public FlagDao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void save(ReviewReport report) {
        report.findings()
            .forEach(finding -> jdbc.sql("""
                    INSERT INTO watcher.flag (agency_cnpj, period_from, period_to, rule, contract_ids, explanation)
                    VALUES (?, ?, ?, ?, ?, ?)
                    ON CONFLICT (agency_cnpj, period_from, period_to, rule, contract_ids)
                    DO UPDATE SET explanation = excluded.explanation, flagged_at = now()""")
                .params(report.cnpj(), report.from(), report.to(), finding.rule(),
                        new SqlParameterValue(Types.ARRAY, "text", finding.contractIds().toArray(String[]::new)),
                        finding.explanation())
                .update());
    }
}
