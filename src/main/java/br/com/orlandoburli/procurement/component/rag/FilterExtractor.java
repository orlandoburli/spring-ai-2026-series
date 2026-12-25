package br.com.orlandoburli.procurement.component.rag;

import br.com.orlandoburli.procurement.model.cost.Stage;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.filter.Filter;

import br.com.orlandoburli.procurement.config.NormsProperties;
import br.com.orlandoburli.procurement.model.ingest.Norm;
import br.com.orlandoburli.procurement.model.rag.SearchFilters;

/** Reads the question's conditions into {@link SearchFilters} and puts the filter in the query context. */
public class FilterExtractor implements QueryTransformer {

    /** Context key of the validated {@link SearchFilters}. */
    public static final String SEARCH_FILTERS = "searchFilters";

    private static final Log log = LogFactory.getLog(FilterExtractor.class);

    private static final String PROMPT = """
        Extract search filters from a question about Brazilian public procurement.
        Fill a field only when the question states it. Leave every other field null.
        state: two letters of the Brazilian state the contracts must be from.
        minValue, maxValue: contract value in reais, only for a condition on contracts.
        A question about the limits or amounts written in a law has no value filter.
        signedFrom, signedTo: signature date of the contracts, yyyy-MM-dd. Today is %s.
        norm: only when the question names one norm, one of these ids:
        %s""";

    private final ChatClient chat;
    private final Set<String> normIds;
    private final String normList;
    private final DegradationPolicy degradation;

    public FilterExtractor(ChatClient.Builder builder, NormsProperties norms, DegradationPolicy degradation) {
        this.degradation = degradation;
        this.chat = builder.build();
        this.normIds = norms.items().stream().map(Norm::id).collect(Collectors.toSet());
        this.normList = norms.items().stream()
            .map(norm -> norm.id() + " = " + norm.title())
            .collect(Collectors.joining("\n"));
    }

    @Override
    public Query transform(Query query) {
        SearchFilters filters = extract(query.text());
        if (filters == null) {
            return query;
        }
        Filter.Expression expression = filters.toExpression();
        if (expression == null) {
            return query;
        }
        log.debug("filters " + filters);
        Map<String, Object> context = new HashMap<>(query.context());
        context.put(SEARCH_FILTERS, filters);
        context.put(VectorStoreDocumentRetriever.FILTER_EXPRESSION, expression);
        return query.mutate().context(context).build();
    }

    private @Nullable SearchFilters extract(String question) {
        try {
            SearchFilters filters = chat.prompt()
                .system(PROMPT.formatted(LocalDate.now(), normList))
                .user(question)
                .call()
                .entity(SearchFilters.class, spec -> spec.useProviderStructuredOutput());
            return filters == null ? null : filters.validated(normIds);
        }
        catch (RuntimeException e) {
            // Without filters the search is only wider.
            degradation.degraded(Stage.FILTERS, e);
            return null;
        }
    }
}
