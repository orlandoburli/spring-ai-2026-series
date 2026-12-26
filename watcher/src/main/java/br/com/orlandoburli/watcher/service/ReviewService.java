package br.com.orlandoburli.watcher.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import br.com.orlandoburli.watcher.client.AssistantClient;
import br.com.orlandoburli.watcher.client.AssistantTools;
import br.com.orlandoburli.watcher.component.Explainer;
import br.com.orlandoburli.watcher.component.FlagRule;
import br.com.orlandoburli.watcher.config.RuleProperties;
import br.com.orlandoburli.watcher.config.WatcherProperties;
import br.com.orlandoburli.watcher.dao.FlagDao;
import br.com.orlandoburli.watcher.model.Finding;
import br.com.orlandoburli.watcher.model.Flag;
import br.com.orlandoburli.watcher.model.ReviewCost;
import br.com.orlandoburli.watcher.model.ReviewReport;
import br.com.orlandoburli.watcher.model.ReviewRequest;

/** Rules first, then one model call for each contract they flag. */
@Service
public class ReviewService {

    private final AssistantClient assistant;
    private final AssistantTools tools;
    private final List<FlagRule> rules;
    private final Explainer explainer;
    private final FlagDao flags;
    private final RuleProperties limits;
    private final WatcherProperties properties;

    public ReviewService(AssistantClient assistant, AssistantTools tools, List<FlagRule> rules,
            Explainer explainer, FlagDao flags, RuleProperties limits, WatcherProperties properties) {
        this.assistant = assistant;
        this.tools = tools;
        this.rules = rules;
        this.explainer = explainer;
        this.flags = flags;
        this.limits = limits;
        this.properties = properties;
    }

    public ReviewReport review(ReviewRequest request) {
        LocalDate to = request.to() == null ? LocalDate.now(Clock.systemUTC()) : request.to();
        LocalDate from = request.from() == null ? to.minusDays(properties.windowDays()) : request.from();
        try (var calls = assistant.open()) {
            var agency = tools.agency(calls, request.agency());
            var activity = tools.activity(calls, agency.cnpj(), from, to);
            List<Flag> found = rules.stream()
                .flatMap(rule -> rule.apply(activity).stream())
                .limit(limits.maxFlags())
                .toList();
            List<Finding> findings = new ArrayList<>();
            ReviewCost cost = ReviewCost.none();
            for (Flag flag : found) {
                var explained = explainer.explain(flag);
                findings.add(new Finding(flag.rule(), flag.contractIds(), explained.text()));
                cost = cost.plus(explained.cost());
            }
            var report = new ReviewReport(agency.name(), agency.cnpj(), from, to, findings, cost);
            flags.save(report);
            return report;
        }
    }
}
