package br.com.orlandoburli.procurement.component.ratelimit;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.component.cost.CostLedger;
import br.com.orlandoburli.procurement.model.cost.CallCost;

/** Debits each model call, at list price, from the client whose question made it. */
@Component
@Profile("!worker")
public class AllowanceCharger {

    private static final Log log = LogFactory.getLog(AllowanceCharger.class);

    private final CostLedger ledger;
    private final Allowance allowance;

    public AllowanceCharger(CostLedger ledger, Allowance allowance) {
        this.ledger = ledger;
        this.allowance = allowance;
    }

    /** Runs on the thread of the call, where the question's ledger is. */
    @EventListener
    public void on(CallCost call) {
        ledger.current().ifPresent(question -> {
            try {
                allowance.charge(question.clientId(), call.cost().listUsd());
            }
            catch (RuntimeException e) {
                log.error("A call was not charged to " + question.clientId(), e);
            }
        });
    }
}
