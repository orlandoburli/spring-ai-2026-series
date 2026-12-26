package br.com.orlandoburli.procurement.component.mcp;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

import java.time.Instant;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;

/** The whole app on a random port, over PostgreSQL with a few contracts and fake tokens. */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.ai.openai.api-key=test", "spring.ai.vectorstore.type=pgvector",
        "spring.ai.vectorstore.pgvector.initialize-schema=true" })
abstract class McpServerFixture {

    static final String READ_TOKEN = "read";

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("pgvector/pgvector:pg17");

    static {
        POSTGRES.start();
    }

    @LocalServerPort
    int port;

    @MockitoBean
    JwtDecoder decoder;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @BeforeEach
    void seed(@Autowired JdbcClient db, @Autowired javax.sql.DataSource dataSource) {
        scopes("procurement.read");
        if (db.sql("SELECT count(*) FROM contract").query(Long.class).single() == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/contract-rows.sql")).execute(dataSource);
        }
    }

    /** Every token from now on carries these scopes. */
    void scopes(String scopes) {
        doAnswer(call -> Jwt.withTokenValue(call.getArgument(0))
            .header("alg", "none")
            .claim("scope", scopes)
            .claim("client_id", "tests")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60))
            .build()).when(decoder).decode(anyString());
    }

    McpSyncClient client(@Nullable String token) {
        var transport = HttpClientStreamableHttpTransport.builder("http://localhost:" + port)
            .endpoint("/mcp")
            .httpRequestCustomizer((request, method, uri, body, context) -> {
                if (token != null) {
                    request.header("Authorization", "Bearer " + token);
                }
            })
            .build();
        var client = McpClient.sync(transport).build();
        client.initialize();
        return client;
    }
}
