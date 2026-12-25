package br.com.orlandoburli.procurement.dao;

import java.util.Objects;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import org.jspecify.annotations.Nullable;

import br.com.orlandoburli.procurement.model.cost.QuestionUsage;

/** One row per question, read by the cost dashboard. */
@Repository
@Profile("!worker")
public class QuestionCostDao {

    private final JdbcClient jdbc;

    public QuestionCostDao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void add(String sessionId, @Nullable String traceId, QuestionUsage usage, boolean degraded) {
        jdbc.sql("""
                INSERT INTO question_cost
                    (session_id, trace_id, cost_usd, list_cost_usd, latency_ms, degraded)
                VALUES (?, NULLIF(?, ''), ?, ?, ?, ?)""")
            .param(sessionId)
            .param(Objects.toString(traceId, ""))
            .param(usage.costUsd())
            .param(usage.listCostUsd())
            .param(usage.latency().toMillis())
            .param(degraded)
            .update();
    }
}
