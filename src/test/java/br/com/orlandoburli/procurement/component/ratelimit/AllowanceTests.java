package br.com.orlandoburli.procurement.component.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.com.orlandoburli.procurement.config.RateLimitConfiguration;
import br.com.orlandoburli.procurement.config.RateLimitProperties;
import br.com.orlandoburli.procurement.exception.AllowanceExceededException;
import br.com.orlandoburli.procurement.exception.LookupLimitException;

@Testcontainers(disabledWithoutDocker = true)
class AllowanceTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("pgvector/pgvector:pg17");

    static final PGSimpleDataSource DATA = new PGSimpleDataSource();

    @BeforeAll
    static void schema() {
        DATA.setUrl(POSTGRES.getJdbcUrl());
        DATA.setUser(POSTGRES.getUsername());
        DATA.setPassword(POSTGRES.getPassword());
        new ResourceDatabasePopulator(new ClassPathResource("db/migration/V3__rate_limit.sql")).execute(DATA);
    }

    @Test
    void aQuestionIsPaidAfterAndTheBalanceGoesBelowZero() {
        var allowance = allowance(Duration.ofHours(1));
        allowance.require("a");

        allowance.charge("a", new BigDecimal("0.80"));

        assertThat(allowance.remainingUsd("a")).isNegative();
        assertThatThrownBy(() -> allowance.require("a")).isInstanceOf(AllowanceExceededException.class)
            .hasMessageContaining("hourly allowance is spent");
        allowance.require("b");
    }

    @Test
    void theRefillOpensTheDoorAgain() throws InterruptedException {
        var allowance = allowance(Duration.ofSeconds(2));
        allowance.charge("c", new BigDecimal("0.60"));
        assertThatThrownBy(() -> allowance.require("c")).isInstanceOf(AllowanceExceededException.class);

        Thread.sleep(1500);

        allowance.require("c");
    }

    @Test
    void lookupsAreLimitedByNumber() {
        var limit = new LookupLimit(new RateLimitConfiguration().rateLimitBuckets(DATA), limits(Duration.ofHours(1)));

        limit.require("d");
        limit.require("d");

        assertThatThrownBy(() -> limit.require("d")).isInstanceOf(LookupLimitException.class)
            .hasMessageContaining("2 a minute");
    }

    private static Allowance allowance(Duration window) {
        return new Allowance(new RateLimitConfiguration().rateLimitBuckets(DATA), limits(window));
    }

    private static RateLimitProperties limits(Duration window) {
        return new RateLimitProperties(new BigDecimal("0.50"), window, Map.of(), 2);
    }
}
