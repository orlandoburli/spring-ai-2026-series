package br.com.orlandoburli.procurement.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import br.com.orlandoburli.procurement.config.BudgetProperties;
import br.com.orlandoburli.procurement.dao.SpendDao;
import br.com.orlandoburli.procurement.model.cost.CallCost;

/**
 * The daily budget, shared by every client. Only charges to the balance count: a subscription
 * quota and free models cost no money.
 */
@Service
@Profile("!worker")
public class BudgetService {

    private static final Log log = LogFactory.getLog(BudgetService.class);
    private static final BigDecimal WARN_AT = new BigDecimal("0.8");

    private final SpendDao spend;
    private final BudgetProperties budget;
    private final Clock clock = Clock.systemUTC();
    private final AtomicReference<LocalDate> warned = new AtomicReference<>();

    public BudgetService(SpendDao spend, BudgetProperties budget, MeterRegistry meters) {
        this.spend = spend;
        this.budget = budget;
        Gauge.builder("procurement.budget.spent", () -> spend.spentOn(today())).register(meters);
        Gauge.builder("procurement.budget.daily", budget::dailyUsd).register(meters);
    }

    /** Called before the first model call of a question. */
    public void check() {
        LocalDate today = today();
        BigDecimal spent = spend.spentOn(today);
        if (spent.compareTo(budget.dailyUsd()) >= 0) {
            throw new BudgetExceededException();
        }
        if (spent.compareTo(budget.dailyUsd().multiply(WARN_AT)) >= 0
                && !today.equals(warned.getAndSet(today))) {
            log.warn("More than 80% of today's budget is spent: US$ " + spent.toPlainString());
        }
    }

    @EventListener
    public void on(CallCost call) {
        if (!"balance".equals(call.cost().billingSource()) || call.cost().usd().signum() == 0) {
            return;
        }
        try {
            spend.add(today(), call.cost().usd());
        }
        catch (RuntimeException e) {
            log.error("A charge was not recorded: US$ " + call.cost().usd().toPlainString(), e);
        }
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
