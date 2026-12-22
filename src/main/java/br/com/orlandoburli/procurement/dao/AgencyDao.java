package br.com.orlandoburli.procurement.dao;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.com.orlandoburli.procurement.model.tool.Agencies;
import br.com.orlandoburli.procurement.model.tool.Agency;
import br.com.orlandoburli.procurement.model.tool.AgencyName;

/** Agencies by name. The words go in as parameters, never into the SQL. */
@Repository
@Profile("!worker")
public class AgencyDao {

    private static final int MAX_AGENCIES = 5;

    private final JdbcClient db;

    public AgencyDao(JdbcClient db) {
        this.db = db;
    }

    public List<Agency> search(AgencyName name, @Nullable String state) {
        var where = new StringBuilder("true");
        Map<String, Object> params = new HashMap<>();
        for (int i = 0; i < name.words().size(); i++) {
            where.append(" AND unaccent(lower(agency_name)) LIKE :w").append(i);
            params.put("w" + i, "%" + name.words().get(i) + "%");
        }
        if (name.cityHall()) {
            where.append(" AND (unaccent(lower(agency_name)) LIKE '%prefeitura%'"
                    + " OR unaccent(lower(agency_name)) LIKE '%municipio%')");
        }
        if (state != null && !state.isBlank()) {
            where.append(" AND state = :state");
            params.put("state", state.strip().toUpperCase(Locale.ROOT));
        }
        return db.sql("""
                SELECT agency_cnpj, max(agency_name) AS name,
                       mode() WITHIN GROUP (ORDER BY state) AS state, count(*) AS contract_count
                FROM contract
                WHERE %s
                GROUP BY agency_cnpj
                ORDER BY contract_count DESC, agency_cnpj
                LIMIT %d""".formatted(where, MAX_AGENCIES))
            .params(params)
            .query((row, n) -> new Agency(row.getString("agency_cnpj"), row.getString("name"), row.getString("state"),
                    row.getLong("contract_count")))
            .list();
    }
}
