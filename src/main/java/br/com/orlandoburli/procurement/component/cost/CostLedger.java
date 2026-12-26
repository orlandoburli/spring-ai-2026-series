package br.com.orlandoburli.procurement.component.cost;

import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import io.micrometer.context.ContextRegistry;

/** The ledger of the question this thread works for. Context propagation carries it to others. */
@Component
public class CostLedger {

    /** Name of the ledger in a Reactor context. */
    public static final String KEY = "procurement.ledger";

    private static final ThreadLocal<QuestionLedger> CURRENT = new ThreadLocal<>();

    static {
        ContextRegistry.getInstance().registerThreadLocalAccessor(KEY, CURRENT);
    }

    public QuestionLedger open(String sessionId, String clientId) {
        var ledger = new QuestionLedger(sessionId, clientId);
        CURRENT.set(ledger);
        return ledger;
    }

    public Optional<QuestionLedger> current() {
        @Nullable QuestionLedger ledger = CURRENT.get();
        return Optional.ofNullable(ledger);
    }

    public void close() {
        CURRENT.remove();
    }
}
