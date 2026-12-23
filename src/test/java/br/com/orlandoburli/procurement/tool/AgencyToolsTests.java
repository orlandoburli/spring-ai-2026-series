package br.com.orlandoburli.procurement.tool;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import br.com.orlandoburli.procurement.dao.AgencyDao;
import br.com.orlandoburli.procurement.model.tool.Agencies;
import br.com.orlandoburli.procurement.model.tool.Agency;
import br.com.orlandoburli.procurement.model.tool.AgencyQuery;
import br.com.orlandoburli.procurement.model.tool.ToolError;

class AgencyToolsTests extends ContractDatabase {

    @Test
    void findsACityHallUnderEitherName() {
        var tools = new AgencyTools(new AgencyDao(db));

        assertThat(((Agencies) tools.findAgencies(new AgencyQuery("Prefeitura de Cuiabá", "mt"))).agencies())
            .extracting(Agency::cnpj)
            .containsExactly("03533064000146");
        assertThat(((Agencies) tools.findAgencies(new AgencyQuery("prefeitura municipal de sinop", null))).agencies())
            .extracting(Agency::name)
            .containsExactly("PREFEITURA MUNICIPAL DE SINOP");
        assertThat(((Agencies) tools.findAgencies(new AgencyQuery("Cuiabá City Hall", "MT"))).agencies())
            .extracting(Agency::cnpj)
            .containsExactly("03533064000146");
        assertThat(((Agencies) tools.findAgencies(new AgencyQuery("city of Sinop", null))).agencies())
            .extracting(Agency::name)
            .containsExactly("PREFEITURA MUNICIPAL DE SINOP");
        assertThat(((Agencies) tools.findAgencies(new AgencyQuery("cuiaba", null))).agencies())
            .extracting(Agency::contractCount)
            .containsExactly(4L, 1L);
        assertThat(tools.findAgencies(new AgencyQuery("de", null))).isInstanceOf(ToolError.class);
    }
}
