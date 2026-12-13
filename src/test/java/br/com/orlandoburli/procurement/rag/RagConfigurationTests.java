package br.com.orlandoburli.procurement.rag;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.rag.Query;

class RagConfigurationTests {

    @Test
    void repeatedQueriesAreSearchedOnce() {
        Query original = new Query("multa por atraso");
        Query other = new Query("sanções por atraso na entrega");

        var expander = RagConfiguration.distinct(query -> List.of(query, other, new Query("multa por atraso")));

        assertThat(expander.expand(original)).containsExactly(original, other);
    }
}
