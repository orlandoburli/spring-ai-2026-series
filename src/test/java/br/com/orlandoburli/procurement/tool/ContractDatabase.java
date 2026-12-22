package br.com.orlandoburli.procurement.tool;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeAll;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;

/** PostgreSQL with a few contracts, for the tests of the tools' SQL. */
@Testcontainers(disabledWithoutDocker = true)
abstract class ContractDatabase {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static final AgencyPeriod NOVEMBER = new AgencyPeriod("03.533.064/0001-46", LocalDate.parse("2026-11-01"),
            LocalDate.parse("2026-11-30"));

    static JdbcClient db;

    @BeforeAll
    static void load() {
        var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword());
        new ResourceDatabasePopulator(new ClassPathResource("db/contract.sql")).execute(dataSource);
        db = JdbcClient.create(dataSource);
        db.sql("""
            INSERT INTO contract VALUES
            ('a', '03533064000146', 'MUNICIPIO DE CUIABA', 'MT', 'Cuiabá', 'Alfa', '11', 'obra', 100, '2026-11-03'),
            ('b', '03533064000146', 'MUNICIPIO DE CUIABA', 'MT', 'Cuiabá', 'Beta', '22', 'luz', 300, '2026-11-04'),
            ('c', '03533064000146', 'MUNICIPIO DE CUIABA', 'MT', 'Cuiabá', 'Alfa', '11', 'água', 200, '2026-11-30'),
            ('d', '03533064000146', 'MUNICIPIO DE CUIABA', 'MT', 'Cuiabá', 'Alfa', '11', 'x', 999, '2026-10-31'),
            ('e', '99999999000199', 'PREFEITURA MUNICIPAL DE SINOP', 'MT', 'Sinop', 'Beta', '22', 'y', 50,
             '2026-11-05'),
            ('f', '33004540000100', 'UNIVERSIDADE DE CUIABA', 'MT', 'Cuiabá', 'Beta', '22', 'z', 10, '2026-11-05')
            """).update();
        db.sql("""
            INSERT INTO contract_load VALUES ('', '2026-11-02', '2026-11-02'), ('', '2026-11-03', '2026-11-06'),
            ('', '2026-12-05', '2026-12-05'), ('03533064000146', '2026-01-01', '2026-01-31')""").update();
    }
}
