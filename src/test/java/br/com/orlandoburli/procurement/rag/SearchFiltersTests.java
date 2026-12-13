package br.com.orlandoburli.procurement.rag;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.pgvector.PgVectorFilterExpressionConverter;

/** The filter as PostgreSQL receives it: a jsonpath condition over the metadata. */
class SearchFiltersTests {

    private static final Set<String> NORMS = Set.of("lei-14133");

    @Test
    void appliesContractConditionsToContractsOnly() {
        SearchFilters filters = new SearchFilters("mt", new BigDecimal("1000000"), null,
                LocalDate.parse("2026-11-01"), null, null);

        assertThat(sql(filters))
            .startsWith("metadata::jsonb @@ '$.\"source\" == \"pncp\" && $.\"uf\" == \"MT\" && $.\"valorGlobal\" >= 1")
            .contains("&& $.\"dataAssinaturaDia\" >= " + LocalDate.parse("2026-11-01").toEpochDay())
            .endsWith("|| $.\"source\" == \"norma\"'::jsonpath");
    }

    @Test
    void narrowsTheNormsWhenOneIsNamed() {
        assertThat(sql(new SearchFilters(null, null, null, null, null, "lei-14133")))
            .isEqualTo("metadata::jsonb @@ '$.\"source\" == \"pncp\" || "
                    + "$.\"source\" == \"norma\" && $.\"norma\" == \"lei-14133\"'::jsonpath");
    }

    @Test
    void dropsWhatCannotBeRightSoTheSearchOnlyGetsWider() {
        SearchFilters filters = new SearchFilters("XX", new BigDecimal("10"), new BigDecimal("5"),
                LocalDate.parse("2026-12-02"), LocalDate.parse("2026-12-01"), "lei-8666").validated(NORMS);

        assertThat(filters).isEqualTo(new SearchFilters(null, null, null, null, null, null));
        assertThat(filters.toExpression()).isNull();
    }

    private static String sql(SearchFilters filters) {
        Filter.Expression expression = Objects.requireNonNull(filters.validated(NORMS).toExpression());
        return new PgVectorFilterExpressionConverter().convertExpression(expression);
    }
	@Test
	void everyFieldIsRequiredAndAcceptsNull() {
		String schema = new BeanOutputConverter<>(SearchFilters.class).getJsonSchema().replaceAll("\\s", "");

		for (RecordComponent field : SearchFilters.class.getRecordComponents()) {
			assertThat(schema).containsPattern("\"" + field.getName() + "\":\\{\"type\":\\[\"[a-z]+\",\"null\"\\]");
		}
		assertThat(schema).contains("\"required\":[\"assinadoAte\",\"assinadoDesde\",\"norma\",\"uf\"");
	}

}
