package br.com.orlandoburli.procurement.component.answer;

import java.util.Set;
import java.util.regex.Matcher;

import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.chat.Citation;
import br.com.orlandoburli.procurement.model.chat.RetrievedSources;

/** Whether a citation points at one of the sources. */
@Component
public class CitationMatcher {

    public boolean matches(Citation citation, RetrievedSources sources) {
        String cited = citation.document() + " " + citation.reference();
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
