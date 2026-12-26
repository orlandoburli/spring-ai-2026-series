package br.com.orlandoburli.procurement.eval.report;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.orlandoburli.procurement.eval.model.Metrics;
import java.util.List;
import org.junit.jupiter.api.Test;

class GateTest {

    private final Metrics baseline = new Metrics(88.9, 95.2, 4.79, 4.97);

    @Test
    void oneMoreCaseWithoutItsFactsPasses() {
        assertThat(Gate.reasons(List.of(), new Metrics(88.9, 90.5, 4.79, 4.97), baseline)).isEmpty();
    }

    @Test
    void twoMoreCasesWithoutTheirFactsFail() {
        assertThat(Gate.reasons(List.of(), new Metrics(88.9, 85.7, 4.79, 4.97), baseline))
            .containsExactly("facts dropped from 95.2 to 85.7");
    }
}
