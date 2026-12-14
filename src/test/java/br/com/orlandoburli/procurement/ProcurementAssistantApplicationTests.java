package br.com.orlandoburli.procurement;

import org.junit.jupiter.api.Test;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionRepository;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Checks that the application context starts. Nothing here calls the model or opens a
 * database connection, so the test needs no network, no OpenCode key and no PostgreSQL.
 */
@SpringBootTest(properties = {
    "spring.ai.openai.api-key=test",
    "spring.ai.vectorstore.type=none",
    "procurement.retrieval.full-text-schema=false",
    "procurement.contracts.schema=false",
    "spring.autoconfigure.exclude=org.springframework.ai.model.session.jdbc.autoconfigure.JdbcSessionRepositoryAutoConfiguration"
})
class ProcurementAssistantApplicationTests {

    @MockitoBean
    VectorStore vectorStore;

    /**
     * Stands for the JDBC repository, which needs a database. A user configuration, not a
     * mock: the session service is only configured when a repository bean is defined.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class NoDatabase {

        @Bean
        SessionRepository sessionRepository() {
            return InMemorySessionRepository.builder().build();
        }
    }

    @Test
    void contextLoads() {
    }
}
