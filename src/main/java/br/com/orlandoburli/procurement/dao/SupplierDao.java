package br.com.orlandoburli.procurement.dao;

import java.time.LocalDate;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.tool.SupplierProfile;
import br.com.orlandoburli.procurement.model.tool.SupplierTotal;

/** Reads of the {@code contract} table by supplier. */
@Repository
@Profile("!worker")
public class SupplierDao {

    private static final int MAX_AGENCIES = 5;

    private final JdbcClient db;

    public SupplierDao(JdbcClient db) {
        this.db = db;
    }

    public List<SupplierTotal> ranking(String cnpj, AgencyPeriod period, int limit) {
        return db.sql("""
                SELECT supplier_tax_id, max(supplier_name) AS name, count(*) AS contract_count,
                       coalesce(sum(total_value), 0) AS total
                FROM contract
                WHERE agency_cnpj = :cnpj AND signed_on BETWEEN :from AND :to AND supplier_tax_id IS NOT NULL
                GROUP BY supplier_tax_id
                ORDER BY total DESC, supplier_tax_id
                LIMIT :limit""")
            .param("cnpj", cnpj)
            .param("from", period.from())
            .param("to", period.to())
            .param("limit", limit)
            .query((row, n) -> new SupplierTotal(row.getString("supplier_tax_id"), row.getString("name"),
                    row.getLong("contract_count"), row.getBigDecimal("total")))
            .list();
    }

    public SupplierProfile profile(String taxId, LocalDate from, LocalDate to) {
        String filter = "FROM contract WHERE supplier_tax_id = :taxId AND signed_on BETWEEN :from AND :to";
        List<String> largest = db.sql("SELECT max(agency_name) " + filter
                + " GROUP BY agency_cnpj ORDER BY sum(total_value) DESC NULLS LAST LIMIT " + MAX_AGENCIES)
            .param("taxId", taxId)
            .param("from", from)
            .param("to", to)
            .query(String.class)
            .list();
        return db.sql("SELECT max(supplier_name) AS name, count(*) AS contract_count, "
                + "coalesce(sum(total_value), 0) AS total, count(DISTINCT agency_cnpj) AS agency_count " + filter)
            .param("taxId", taxId)
            .param("from", from)
            .param("to", to)
            .query((row, n) -> new SupplierProfile(taxId, row.getString("name"), row.getLong("contract_count"),
                    row.getBigDecimal("total"), row.getLong("agency_count"), largest))
            .single();
    }
}
