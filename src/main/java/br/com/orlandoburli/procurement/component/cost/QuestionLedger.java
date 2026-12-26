package br.com.orlandoburli.procurement.component.cost;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import br.com.orlandoburli.procurement.model.cost.CallCost;
import br.com.orlandoburli.procurement.model.cost.QuestionUsage;
import br.com.orlandoburli.procurement.model.cost.Stage;

/** What one question has used so far. Several threads add to it. */
public class QuestionLedger {

    private final String sessionId;
    private final String clientId;
    private final long started = System.nanoTime();
    private final List<CallCost> calls = new CopyOnWriteArrayList<>();
    private final Set<Stage> degraded = ConcurrentHashMap.newKeySet();

    public QuestionLedger(String sessionId, String clientId) {
        this.sessionId = sessionId;
        this.clientId = clientId;
    }

    public String sessionId() {
        return sessionId;
    }

    public String clientId() {
        return clientId;
    }

    public void add(CallCost call) {
        calls.add(call);
    }

    public void degraded(Stage stage) {
        degraded.add(stage);
    }

    public boolean isDegraded() {
        return !degraded.isEmpty();
    }

    public Map<String, BigDecimal> listCostByStage() {
        var totals = new TreeMap<String, BigDecimal>();
        calls.forEach(c -> totals.merge(c.stage().key(), c.cost().listUsd(), BigDecimal::add));
        return totals;
    }

    public QuestionUsage usage() {
        return new QuestionUsage(calls.stream().mapToLong(CallCost::inputTokens).sum(),
                calls.stream().mapToLong(CallCost::outputTokens).sum(),
                sum(c -> c.cost().usd()), sum(c -> c.cost().listUsd()),
                Duration.ofNanos(System.nanoTime() - started));
    }

    private BigDecimal sum(Function<CallCost, BigDecimal> value) {
        return calls.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
