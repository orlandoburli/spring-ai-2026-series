package br.com.orlandoburli.procurement.tool;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import br.com.orlandoburli.procurement.dao.ContractDao;
import br.com.orlandoburli.procurement.dao.CoverageDao;
import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.tool.ContractSummary;
import br.com.orlandoburli.procurement.model.tool.Contracts;
import br.com.orlandoburli.procurement.model.tool.ToolError;
import br.com.orlandoburli.procurement.model.tool.Totals;

class ContractQueryToolsTests extends ContractDatabase {

    private static ContractQueryTools tools() {
        return new ContractQueryTools(new ContractDao(db), new CoverageDao(db));
    }

    @Test
    void countsAndSumsThePeriodAndSaysWhichDaysWereLoaded() {
        var totals = (Totals) tools().agencyTotals(NOVEMBER);

        assertThat(totals.contractCount()).isEqualTo(3);
        assertThat(totals.totalValue()).isEqualByComparingTo("600");
        assertThat(totals.medianValue()).isEqualByComparingTo("200");
        assertThat(totals.lastSigned()).isEqualTo(LocalDate.parse("2026-11-30"));
        // The agency's own download and the days of every agency, with the gap in between.
        assertThat(totals.loadedPublications())
            .containsExactly("2026-01-01 to 2026-01-31", "2026-11-02 to 2026-11-06", "2026-12-05");
    }

    @Test
    void returnsNoMedianWhenThereIsNothing() {
        var totals = (Totals) tools().agencyTotals(
                new AgencyPeriod("03533064000146", LocalDate.parse("2024-01-01"), LocalDate.parse("2024-12-31")));

        assertThat(totals.contractCount()).isZero();
        assertThat(totals.totalValue()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(totals.medianValue()).isNull();
    }

    @Test
    void listsTheLargestContracts() {
        assertThat(((Contracts) tools().largestContracts(NOVEMBER, 2)).contracts())
            .extracting(ContractSummary::controlNumber)
            .containsExactly("b", "c");
    }

    @Test
    void answersWithAMessageForArgumentsOutOfRange() {
        var year = new AgencyPeriod("1", LocalDate.parse("2026-01-01"), LocalDate.parse("2027-01-01"));
        var backwards = new AgencyPeriod("1", LocalDate.parse("2026-02-01"), LocalDate.parse("2026-01-01"));

        assertThat(tools().agencyTotals(year)).isEqualTo(new ToolError("use a period of at most 12 months"));
        assertThat(tools().agencyTotals(backwards)).isInstanceOf(ToolError.class);
        assertThat(tools().largestContracts(NOVEMBER, 11)).isEqualTo(new ToolError("limit goes from 1 to 10"));
        assertThat(Periods.problem(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"))).isNull();
    }
}
