package br.com.orlandoburli.procurement.dao;

import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.tool.CategoryTotal;

/** An agency's contracts of a period, grouped by category. */
@Repository
@Profile("!worker")
public class CategoryDao {

    private final JdbcClient db;

    public CategoryDao(JdbcClient db) {
        this.db = db;
    }

    /** The largest total first. */
    public List<CategoryTotal> totals(String cnpj, AgencyPeriod period) {
        return db.sql("""
                SELECT coalesce(category, 'Sem categoria') AS name, count(*) AS contract_count,
                       coalesce(sum(total_value), 0) AS total
                FROM contract
                WHERE agency_cnpj = :cnpj AND signed_on BETWEEN :from AND :to
                GROUP BY name
                ORDER BY total DESC, name""")
            .param("cnpj", cnpj)
            .param("from", period.from())
            .param("to", period.to())
            .query((row, n) -> new CategoryTotal(row.getString("name"), row.getLong("contract_count"),
                    row.getBigDecimal("total")))
            .list();
    }
}
