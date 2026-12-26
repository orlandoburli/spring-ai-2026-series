package br.com.orlandoburli.watcher.job;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.watcher.config.WatcherProperties;
import br.com.orlandoburli.watcher.model.ReviewRequest;
import br.com.orlandoburli.watcher.service.ReviewService;

/** After the night's ingestion, reviews the configured agencies. */
@Component
public class DailyReview {

    private static final Log log = LogFactory.getLog(DailyReview.class);

    private final WatcherProperties properties;
    private final ReviewService reviews;

    public DailyReview(WatcherProperties properties, ReviewService reviews) {
        this.properties = properties;
        this.reviews = reviews;
    }

    @Scheduled(cron = "${watcher.schedule:0 0 6 * * *}")
    public void run() {
        for (String agency : properties.sweepAgencies()) {
            try {
                var report = reviews.review(new ReviewRequest(agency, null, null));
                log.info("Reviewed " + report.cnpj() + ": " + report.findings().size() + " finding(s)");
            }
            catch (RuntimeException e) {
                log.error("Review failed for " + agency, e);
            }
        }
    }
}
