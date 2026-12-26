package br.com.orlandoburli.procurement.component.ratelimit;

import java.util.LinkedHashSet;

import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.config.RateLimitProperties;
import br.com.orlandoburli.procurement.dao.QuestionCostDao;
import br.com.orlandoburli.procurement.model.ratelimit.AllowanceReport;
import br.com.orlandoburli.procurement.model.ratelimit.ClientAllowance;

/** What each client has left: those with an override and those seen in the last day. */
@Component
@Profile("!worker & !ingest")
@Endpoint(id = "allowances")
public class AllowancesEndpoint {

    private final Allowance allowance;
    private final RateLimitProperties limits;
    private final QuestionCostDao questions;

    public AllowancesEndpoint(Allowance allowance, RateLimitProperties limits, QuestionCostDao questions) {
        this.allowance = allowance;
        this.limits = limits;
        this.questions = questions;
    }

    @ReadOperation
    public AllowanceReport allowances() {
        var clients = new LinkedHashSet<>(limits.clients().keySet());
        clients.addAll(questions.recentClients());
        return new AllowanceReport(clients.stream()
            .map(id -> new ClientAllowance(id, limits.allowanceFor(id), allowance.remainingUsd(id)))
            .toList());
    }
}
