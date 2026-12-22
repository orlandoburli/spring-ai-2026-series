package br.com.orlandoburli.procurement.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import org.junit.jupiter.api.Test;

import br.com.orlandoburli.procurement.dao.CoverageDao;
import br.com.orlandoburli.procurement.dao.SupplierDao;
import br.com.orlandoburli.procurement.model.tool.SupplierComparison;
import br.com.orlandoburli.procurement.model.tool.SupplierTotal;
import br.com.orlandoburli.procurement.model.tool.Suppliers;
import br.com.orlandoburli.procurement.model.tool.ToolError;

class SupplierToolsTests extends ContractDatabase {

    private static SupplierTools tools() {
        return new SupplierTools(new SupplierDao(db), new CoverageDao(db));
    }

    @Test
    void comparesTwoSuppliers() {
        var comparison = (SupplierComparison) tools().compareSuppliers("11", "22", NOVEMBER.from(), NOVEMBER.to());

        assertThat(comparison.a().contractCount()).isEqualTo(2);
        assertThat(comparison.a().totalValue()).isEqualByComparingTo("300");
        assertThat(comparison.b().agencyCount()).isEqualTo(3);
        assertThat(comparison.b().topAgencies()).first().isEqualTo("MUNICIPIO DE CUIABA");
    }

    @Test
    void ranksSuppliersByTotalAndNotByTheLargestContract() {
        // Beta has the largest contract, 300; Alfa's two add up to the same, so the CNPJ decides.
        assertThat(((Suppliers) tools().topSuppliers(NOVEMBER, 2)).suppliers())
            .extracting(SupplierTotal::name, SupplierTotal::contractCount)
            .containsExactly(tuple("Alfa", 2L), tuple("Beta", 1L));
        assertThat(tools().topSuppliers(NOVEMBER, 0)).isEqualTo(new ToolError("limit goes from 1 to 10"));
    }
}
