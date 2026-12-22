package br.com.orlandoburli.procurement;

import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionRepository;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Stands for the JDBC repository, which needs a database. A user configuration, not a
 * mock: the session service is only configured when a repository bean is defined.
 */
@TestConfiguration(proxyBeanMethods = false)
class NoDatabaseConfiguration {

    @Bean
    SessionRepository sessionRepository() {
        return InMemorySessionRepository.builder().build();
    }
}
