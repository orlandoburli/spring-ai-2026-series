package br.com.orlandoburli.procurement.dao;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import org.jspecify.annotations.Nullable;

import br.com.orlandoburli.procurement.component.cost.QuestionLedger;
import br.com.orlandoburli.procurement.model.cost.QuestionUsage;
import br.com.orlandoburli.procurement.model.cost.Stage;

/** One row per question, read by the cost dashboard. */
@Repository
@Profile("!worker")
public class QuestionCostDao {

    private final JdbcClient jdbc;

    public QuestionCostDao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void add(QuestionLedger question, @Nullable String traceId, QuestionUsage usage) {
        jdbc.sql("""
                INSERT INTO question_cost
                    (session_id, client_id, trace_id, cost_usd, list_cost_usd, latency_ms, degraded,
                     watcher_list_cost_usd)
                VALUES (?, ?, NULLIF(?, ''), ?, ?, ?, ?, ?)""")
            .param(question.sessionId())
            .param(question.clientId())
            .param(Objects.toString(traceId, ""))
            .param(usage.costUsd())
            .param(usage.listCostUsd())
            .param(usage.latency().toMillis())
            .param(question.isDegraded())
            .param(question.listCostByStage().getOrDefault(Stage.WATCHER.key(), BigDecimal.ZERO))
            .update();
    }

    public List<String> recentClients() {
        return jdbc.sql("""
                SELECT DISTINCT client_id FROM question_cost
                WHERE at > now() - interval '1 day' ORDER BY client_id""")
            .query(String.class)
            .list();
    }
}
