package br.com.orlandoburli.procurement.eval;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * A database of its own, filled with the fixed corpus by the normal ingestion job before the
 * first question. The live index is never touched.
 */
@SpringBootTest(properties = "ingest.data-dir=src/test/resources/eval/corpus")
@ActiveProfiles("ingest")
abstract class EvalContext {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        POSTGRES.start();
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    static String judgeModel() {
        return System.getProperty("eval.judge-model", "kimi-k3.1-pro");
    }
}
