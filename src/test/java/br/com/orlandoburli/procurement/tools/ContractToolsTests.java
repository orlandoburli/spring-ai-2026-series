package br.com.orlandoburli.procurement.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.com.orlandoburli.procurement.tools.ContractTools.AgencyQuery;
import br.com.orlandoburli.procurement.tools.ContractTools.Period;

/** The tools' SQL against PostgreSQL. */
@Testcontainers(disabledWithoutDocker = true)
class ContractToolsTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    private static final Period NOVEMBER = new Period("03.533.064/0001-46", LocalDate.parse("2026-11-01"),
            LocalDate.parse("2026-11-30"));

    private static ContractTools tools;

    @BeforeAll
    static void load() {
        var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword());
        new ResourceDatabasePopulator(new ClassPathResource("db/contrato.sql")).execute(dataSource);
        JdbcClient db = JdbcClient.create(dataSource);
        db.sql("""
            INSERT INTO contrato VALUES
            ('a', '03533064000146', 'MUNICIPIO DE CUIABA', 'MT', 'Cuiabá', 'Alfa', '11', 'obra', 100, '2026-11-03'),
            ('b', '03533064000146', 'MUNICIPIO DE CUIABA', 'MT', 'Cuiabá', 'Beta', '22', 'luz', 300, '2026-11-04'),
            ('c', '03533064000146', 'MUNICIPIO DE CUIABA', 'MT', 'Cuiabá', 'Alfa', '11', 'água', 200, '2026-11-30'),
            ('d', '03533064000146', 'MUNICIPIO DE CUIABA', 'MT', 'Cuiabá', 'Alfa', '11', 'x', 999, '2026-10-31'),
            ('e', '99999999000199', 'PREFEITURA MUNICIPAL DE SINOP', 'MT', 'Sinop', 'Beta', '22', 'y', 50,
             '2026-11-05'),
            ('f', '33004540000100', 'UNIVERSIDADE DE CUIABA', 'MT', 'Cuiabá', 'Beta', '22', 'z', 10, '2026-11-05')
            """).update();
        db.sql("""
            INSERT INTO contrato_carga VALUES ('', '2026-11-02', '2026-11-02'), ('', '2026-11-03', '2026-11-06'),
            ('', '2026-12-05', '2026-12-05'), ('03533064000146', '2026-01-01', '2026-01-31')""").update();
        tools = new ContractTools(db);
    }

    @Test
    void findsACityHallUnderEitherName() {
        assertThat(((ContractTools.Agencies) tools.buscarOrgaos(new AgencyQuery("Prefeitura de Cuiabá", "mt")))
            .orgaos()).extracting(ContractTools.Agency::cnpj).containsExactly("03533064000146");
        assertThat(((ContractTools.Agencies) tools.buscarOrgaos(new AgencyQuery("prefeitura municipal de sinop",
                null))).orgaos()).extracting(ContractTools.Agency::nome)
            .containsExactly("PREFEITURA MUNICIPAL DE SINOP");
        assertThat(((ContractTools.Agencies) tools.buscarOrgaos(new AgencyQuery("cuiaba", null))).orgaos())
            .extracting(ContractTools.Agency::contratos)
            .containsExactly(4L, 1L);
        assertThat(tools.buscarOrgaos(new AgencyQuery("de", null))).isInstanceOf(ToolError.class);
    }

    @Test
    void countsAndSumsThePeriodAndSaysWhichDaysWereLoaded() {
        var totals = (ContractTools.Totals) tools.totaisDoOrgao(NOVEMBER);

        assertThat(totals.contratos()).isEqualTo(3);
        assertThat(totals.valorTotal()).isEqualByComparingTo("600");
        assertThat(totals.valorMediano()).isEqualByComparingTo("200");
        assertThat(totals.ultimaAssinatura()).isEqualTo(LocalDate.parse("2026-11-30"));
        // The agency's own download and the days of every agency, with the gap in between.
        assertThat(totals.publicacoesCarregadas())
            .containsExactly("2026-01-01 a 2026-01-31", "2026-11-02 a 2026-11-06", "2026-12-05");
    }

    @Test
    void returnsNoMedianWhenThereIsNothing() {
        var totals = (ContractTools.Totals) tools.totaisDoOrgao(
                new Period("03533064000146", LocalDate.parse("2024-01-01"), LocalDate.parse("2024-12-31")));

        assertThat(totals.contratos()).isZero();
        assertThat(totals.valorTotal()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(totals.valorMediano()).isNull();
    }

    @Test
    void listsTheLargestAndComparesSuppliers() {
        assertThat(((ContractTools.Contracts) tools.maioresContratos(NOVEMBER, 2)).contratos())
            .extracting(ContractTools.ContractSummary::numeroControlePNCP)
            .containsExactly("b", "c");

        var comparison = (ContractTools.SupplierComparison) tools.compararFornecedores("11", "22", NOVEMBER.de(),
                NOVEMBER.ate());
        assertThat(comparison.a().contratos()).isEqualTo(2);
        assertThat(comparison.a().valorTotal()).isEqualByComparingTo("300");
        assertThat(comparison.b().orgaos()).isEqualTo(3);
        assertThat(comparison.b().maioresOrgaos()).first().isEqualTo("MUNICIPIO DE CUIABA");
    }

    @Test
    void ranksSuppliersByTotalAndNotByTheLargestContract() {
        // Beta has the largest contract, 300; Alfa's two add up to the same, so the CNPJ decides.
        assertThat(((ContractTools.Suppliers) tools.maioresFornecedores(NOVEMBER, 2)).fornecedores())
            .extracting(ContractTools.SupplierTotal::nome, ContractTools.SupplierTotal::contratos)
            .containsExactly(tuple("Alfa", 2L), tuple("Beta", 1L));
        assertThat(tools.maioresFornecedores(NOVEMBER, 0)).isEqualTo(new ToolError("limite goes from 1 to 10"));
    }

    @Test
    void answersWithAMessageForArgumentsOutOfRange() {
        var year = new Period("1", LocalDate.parse("2026-01-01"), LocalDate.parse("2027-01-01"));
        var backwards = new Period("1", LocalDate.parse("2026-02-01"), LocalDate.parse("2026-01-01"));

        assertThat(tools.totaisDoOrgao(year)).isEqualTo(new ToolError("use a period of at most 12 months"));
        assertThat(tools.totaisDoOrgao(backwards)).isInstanceOf(ToolError.class);
        assertThat(tools.maioresContratos(NOVEMBER, 11)).isEqualTo(new ToolError("limite goes from 1 to 10"));
        assertThat(Periods.problem(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"))).isNull();
    }
}
