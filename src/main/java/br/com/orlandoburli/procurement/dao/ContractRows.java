package br.com.orlandoburli.procurement.dao;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.ingest.PncpContract;

/** Each contract as a row of {@code contract}, beside its document in the vector store. */
@Component
@Profile("!worker")
public class ContractRows {

    /** What numeric(18,2) holds. PNCP has typing mistakes larger than this. */
    private static final BigDecimal LIMIT = BigDecimal.ONE.movePointRight(16);

    private static final String UPSERT = """
        INSERT INTO contract (control_number, agency_cnpj, agency_name, state, city,
                              supplier_name, supplier_tax_id, subject, total_value, signed_on,
                              category)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT (control_number) DO UPDATE SET
            agency_cnpj = excluded.agency_cnpj, agency_name = excluded.agency_name, state = excluded.state,
            city = excluded.city, supplier_name = excluded.supplier_name,
            supplier_tax_id = excluded.supplier_tax_id, subject = excluded.subject,
            total_value = excluded.total_value, signed_on = excluded.signed_on,
            category = excluded.category""";

    private final JdbcTemplate db;

    public ContractRows(JdbcTemplate db) {
        this.db = db;
    }

    public void upsert(List<PncpContract> contracts) {
        db.batchUpdate(UPSERT, contracts, 1_000, (statement, c) -> {
            var unit = c.unit();
            BigDecimal value = c.totalValue();
            LocalDate signed = c.signedOn();
            statement.setString(1, c.controlNumber());
            statement.setString(2, c.agency().cnpj());
            statement.setString(3, c.agency().name());
            statement.setString(4, unit == null ? null : unit.state());
            statement.setString(5, unit == null ? null : unit.city());
            statement.setString(6, c.supplierName());
            statement.setString(7, c.supplierTaxId());
            statement.setString(8, c.subject());
            statement.setBigDecimal(9, value == null || value.abs().compareTo(LIMIT) >= 0 ? null : value);
            statement.setDate(10, signed == null ? null : Date.valueOf(signed));
            var category = c.category();
            statement.setString(11, category == null ? null : category.name());
        });
    }

    /** Records that the contracts published from {@code from} to {@code to} are in the table. */
    public void loaded(@Nullable String agencyCnpj, LocalDate from, LocalDate to) {
        db.update("INSERT INTO contract_load (agency_cnpj, from_day, to_day) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                agencyCnpj == null ? "" : agencyCnpj, Date.valueOf(from), Date.valueOf(to));
    }
}
