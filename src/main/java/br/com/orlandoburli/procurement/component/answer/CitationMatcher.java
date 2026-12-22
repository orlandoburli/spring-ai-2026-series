package br.com.orlandoburli.procurement.component.answer;

import java.util.Set;
import java.util.regex.Matcher;

import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.chat.Citation;
import br.com.orlandoburli.procurement.model.chat.RetrievedSources;

/** Whether a citation points at one of the sources. */
@Component
public class CitationMatcher {

    /** The document name of a citation of a tool result. */
    private static final String TOOL = "TOOL";

    public boolean matches(Citation citation, RetrievedSources sources) {
        String cited = citation.document() + " " + citation.reference();
        if (citation.document().strip().equalsIgnoreCase(TOOL)) {
            // However the model writes it, the name, identifiers and dates have to be there.
            return sources.toolCalls().stream()
                .anyMatch(call -> citation.reference().contains(call.name())
                        && call.arguments().stream().allMatch(citation.reference()::contains));
        }
        return sources.contracts().stream().anyMatch(cited::contains) || matchesArticles(citation, sources);
    }

    private boolean matchesArticles(Citation citation, RetrievedSources sources) {
        Matcher number = CitationPatterns.NORM_NUMBER.matcher(citation.document());
        Set<String> articles = number.find() ? sources.norms().get(number.group()) : null;
        if (articles == null) {
            return false;
        }
        Matcher reference = CitationPatterns.REFERENCE.matcher(citation.reference());
        boolean found = false;
        while (reference.find()) {
            if (!articles.contains(reference.group(1).toUpperCase())) {
                return false;
            }
            found = true;
        }
        return found;
    }
}
