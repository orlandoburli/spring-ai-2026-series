package br.com.orlandoburli.procurement.dao;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * The publication days loaded for an agency, as ranges. A minimum and a maximum would
 * hide the days in between that nobody downloaded.
 */
@Repository
@Profile("!worker")
public class CoverageDao {

    private final JdbcClient db;

    public CoverageDao(JdbcClient db) {
        this.db = db;
    }

    public List<String> of(String cnpj) {
        List<LocalDate[]> ranges = new ArrayList<>();
        db.sql("SELECT from_day, to_day FROM contract_load WHERE agency_cnpj IN ('', :cnpj) ORDER BY from_day, to_day")
            .param("cnpj", cnpj)
            .query((row, n) -> new LocalDate[] { row.getDate("from_day").toLocalDate(), row.getDate("to_day").toLocalDate() })
            .list()
            .forEach(next -> {
                LocalDate[] last = ranges.isEmpty() ? null : ranges.getLast();
                if (last == null || next[0].isAfter(last[1].plusDays(1))) {
                    ranges.add(next);
                }
                else if (next[1].isAfter(last[1])) {
                    last[1] = next[1];
                }
            });
        return ranges.stream()
            .map(range -> range[0].equals(range[1]) ? range[0].toString() : range[0] + " to " + range[1])
            .toList();
    }
}
