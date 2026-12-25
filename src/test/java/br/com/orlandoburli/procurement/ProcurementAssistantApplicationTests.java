package br.com.orlandoburli.procurement;

import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Checks that the application context starts. Nothing here calls the model or opens a
 * database connection, so the test needs no network, no OpenCode key and no PostgreSQL.
 */
@SpringBootTest(properties = {
        "spring.flyway.enabled=false",
    "spring.ai.openai.api-key=test",
    "spring.ai.vectorstore.type=none",
    "procurement.retrieval.full-text-schema=false",
    "procurement.contracts.schema=false",
    "spring.autoconfigure.exclude=org.springframework.ai.model.session.jdbc.autoconfigure.JdbcSessionRepositoryAutoConfiguration"
})
@Import(NoDatabaseConfiguration.class)
class ProcurementAssistantApplicationTests {

    @MockitoBean
    VectorStore vectorStore;

    @Test
    void contextLoads() {
    }
}
