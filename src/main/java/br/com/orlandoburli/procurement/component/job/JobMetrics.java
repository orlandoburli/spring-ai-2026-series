package br.com.orlandoburli.procurement.component.job;

import io.micrometer.core.instrument.Tags;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.MeterRegistry;

/**
 * What the batch jobs did. They exit when done, and the OTLP registry sends these once more
 * while the application closes. The alert reads the age of the last success.
 */
@Component
@Profile({ "worker", "ingest" })
public class JobMetrics {

    private final MeterRegistry registry;

    public JobMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    public void contractsFetched(long count) {
        registry.counter("procurement.ingest.contracts.fetched").increment(count);
    }

    public void articlesEmbedded(int count) {
        registry.counter("procurement.ingest.articles.embedded").increment(count);
    }

    public void succeeded(String task) {
        registry.gauge("procurement.ingest.last-success", Tags.of("task", task),
                new AtomicLong()).set(Instant.now().getEpochSecond());
    }

    /** PNCP publishes contracts every working day, so none on one of them means a failure. */
    public void requireContracts(long count, LocalDate from, LocalDate to) {
        boolean weekday = from.datesUntil(to.plusDays(1))
            .anyMatch(day -> day.getDayOfWeek().compareTo(DayOfWeek.FRIDAY) <= 0);
        if (count == 0 && weekday) {
            throw new IllegalStateException("No contracts from %s to %s, which include a weekday".formatted(from, to));
        }
    }
}
