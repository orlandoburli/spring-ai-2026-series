package br.com.orlandoburli.procurement.tool;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import br.com.orlandoburli.procurement.dao.CategoryDao;
import br.com.orlandoburli.procurement.dao.CoverageDao;
import br.com.orlandoburli.procurement.model.tool.Categories;
import br.com.orlandoburli.procurement.model.tool.CategoryTotal;

class CategoryToolsTests extends ContractDatabase {

    @Test
    void countsAndSumsThePeriodByCategory() {
        db.sql("UPDATE contract SET category = 'Obras' WHERE control_number = 'b'").update();

        var result = (Categories) new CategoryTools(new CategoryDao(db), new CoverageDao(db))
            .contractsByCategory(NOVEMBER);

        assertThat(result.categories()).extracting(CategoryTotal::category)
            .containsExactlyInAnyOrder("Obras", "Sem categoria");
        assertThat(result.categories()).extracting(CategoryTotal::contractCount).containsExactlyInAnyOrder(1L, 2L);
    }
}
