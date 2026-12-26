package br.com.orlandoburli.procurement.component.cost;

import java.math.BigDecimal;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import br.com.orlandoburli.procurement.dao.QuestionCostDao;
import br.com.orlandoburli.procurement.model.cost.QuestionUsage;

/** One log line, one row and the metrics of a finished question. */
@Component
@Profile("!worker")
public class QuestionReport {

    private static final Log log = LogFactory.getLog(QuestionReport.class);

    private final QuestionCostDao rows;
    private final MeterRegistry meters;
    private final ObjectProvider<Tracer> tracer;
    private final DistributionSummary cost;

    public QuestionReport(QuestionCostDao rows, MeterRegistry meters, ObjectProvider<Tracer> tracer) {
        this.rows = rows;
        this.meters = meters;
        this.tracer = tracer;
        // At list price: under a subscription the charge is zero and says nothing.
        this.cost = DistributionSummary.builder("procurement.question.cost")
            .publishPercentiles(0.5, 0.95)
            .register(meters);
    }

    public void finished(QuestionLedger question) {
        QuestionUsage usage = question.usage();
        BigDecimal list = usage.listCostUsd();
        log.info("question session=" + question.sessionId() + " client=" + question.clientId() + " charged=" + usage.costUsd().toPlainString()
                + " list=" + list.toPlainString() + " stages=" + question.listCostByStage());
        cost.record(list.doubleValue());
        meters.counter("procurement.questions", "degraded", Boolean.toString(question.isDegraded())).increment();
        Tracer current = tracer.getIfAvailable();
        Span span = current == null ? null : current.currentSpan();
        if (span != null) {
            span.tag("session.id", question.sessionId());
            span.tag("client.id", question.clientId());
        }
        try {
            rows.add(question, span == null ? null : span.context().traceId(), usage);
        }
        catch (RuntimeException e) {
            log.error("Question cost not stored", e);
        }
    }
}
