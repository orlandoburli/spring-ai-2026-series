package br.com.orlandoburli.procurement.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.tool.ContractSummary;
import br.com.orlandoburli.procurement.model.tool.Totals;

/** Reads of the {@code contract} table by agency and period. */
@Repository
@Profile("!worker")
public class ContractDao {

    private static final int MAX_OBJECT_CHARS = 200;

    private final JdbcClient db;

    public ContractDao(JdbcClient db) {
        this.db = db;
    }

    public Totals totals(String cnpj, AgencyPeriod period, List<String> coverage) {
        return db.sql("""
                SELECT count(*) AS contract_count, coalesce(sum(total_value), 0) AS total,
                       (percentile_cont(0.5) WITHIN GROUP (ORDER BY total_value))::numeric(18,2) AS median,
                       min(signed_on) AS first_signed, max(signed_on) AS last_signed
                FROM contract
                WHERE agency_cnpj = :cnpj AND signed_on BETWEEN :from AND :to""")
            .param("cnpj", cnpj)
            .param("from", period.from())
            .param("to", period.to())
            .query((row, n) -> new Totals(row.getLong("contract_count"), row.getBigDecimal("total"),
                    row.getBigDecimal("median"), date(row, "first_signed"), date(row, "last_signed"), coverage))
            .single();
    }

    public List<ContractSummary> largest(String cnpj, AgencyPeriod period, int limit) {
        return db.sql("""
                SELECT control_number, supplier_name, supplier_tax_id, left(subject, :chars) AS subject,
                       total_value, signed_on, category
                FROM contract
                WHERE agency_cnpj = :cnpj AND signed_on BETWEEN :from AND :to
                ORDER BY total_value DESC NULLS LAST, control_number
                LIMIT :limit""")
            .param("chars", MAX_OBJECT_CHARS)
            .param("cnpj", cnpj)
            .param("from", period.from())
            .param("to", period.to())
            .param("limit", limit)
            .query((row, n) -> new ContractSummary(row.getString("control_number"),
                    row.getString("supplier_name"), row.getString("supplier_tax_id"), row.getString("subject"),
                    row.getBigDecimal("total_value"), date(row, "signed_on"),
                    row.getString("category")))
            .list();
    }

    private static @Nullable LocalDate date(ResultSet row, String column) throws SQLException {
        var date = row.getDate(column);
        return date == null ? null : date.toLocalDate();
    }
}
