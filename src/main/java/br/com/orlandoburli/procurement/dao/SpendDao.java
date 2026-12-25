package br.com.orlandoburli.procurement.dao;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The balance spent per day. */
@Repository
@Profile("!worker")
public class SpendDao {

    private final JdbcClient jdbc;

    public SpendDao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void add(LocalDate day, BigDecimal usd) {
        jdbc.sql("""
                INSERT INTO daily_spend (day, usd) VALUES (?, ?)
                ON CONFLICT (day) DO UPDATE SET usd = daily_spend.usd + EXCLUDED.usd""")
            .params(day, usd)
            .update();
    }

    public BigDecimal spentOn(LocalDate day) {
        return jdbc.sql("SELECT usd FROM daily_spend WHERE day = ?")
            .param(day)
            .query(BigDecimal.class)
            .optional()
            .orElse(BigDecimal.ZERO);
    }
}
