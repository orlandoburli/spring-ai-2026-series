package br.com.orlandoburli.procurement.job;

import java.time.Instant;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.ai.session.SessionService;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** A session expires after {@code spring.ai.session.time-to-live}; this removes its rows. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@Profile("!worker & !ingest")
public class SessionCleanup {

    private static final Log log = LogFactory.getLog(SessionCleanup.class);

    private final SessionService sessions;

    public SessionCleanup(SessionService sessions) {
        this.sessions = sessions;
    }

    @Scheduled(cron = "0 30 3 * * *")
    public void deleteExpired() {
        int deleted = sessions.deleteExpiredSessions(Instant.now());
        log.info("Deleted " + deleted + " expired sessions");
    }
}
