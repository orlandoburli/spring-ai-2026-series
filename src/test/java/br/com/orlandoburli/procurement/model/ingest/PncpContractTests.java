package br.com.orlandoburli.procurement.model.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PncpContractTests {

    private static PncpContract contract(String global, String initial) {
        return new PncpContract("1", new PncpAgency("2", "Sinop"), null, null, null, null,
                new BigDecimal(global), null, null, new BigDecimal(initial));
    }

    @Test
    void usesTheInitialValueWhenTheGlobalOneIsZero() {
        assertThat(contract("0.0", "150000").totalValue()).isEqualByComparingTo("150000");
    }

    @Test
    void keepsTheGlobalValueWhenThereIsOne() {
        assertThat(contract("200", "150").totalValue()).isEqualByComparingTo("200");
    }
}
