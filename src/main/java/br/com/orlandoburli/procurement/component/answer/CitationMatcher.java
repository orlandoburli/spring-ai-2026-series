package br.com.orlandoburli.procurement.component.answer;

import java.util.regex.Matcher;

import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.chat.Citation;
import br.com.orlandoburli.procurement.model.chat.RetrievedSources;

/** Whether a citation points at one of the sources. */
@Component
public class CitationMatcher {

    public boolean matches(Citation citation, RetrievedSources sources) {
        String cited = citation.document() + " " + citation.reference();
        if (sources.contracts().stream().anyMatch(cited::contains)) {
            return true;
        }
        if (!citation.document().contains("14.133")) {
            return false;
        }
        Matcher reference = CitationPatterns.REFERENCE.matcher(citation.reference());
        boolean found = false;
        while (reference.find()) {
            if (!sources.articles().contains(reference.group(1).toUpperCase())) {
                return false;
            }
            found = true;
        }
        return found;
    }
}
