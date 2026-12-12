package br.com.orlandoburli.procurement.chat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.ai.document.Document;

/** What the model was given, and therefore what it may cite. */
record RetrievedSources(Set<String> contracts, Set<String> articles) {

    // A heading inside a law document. Article 178 carries several (337-E to 337-P).
    private static final Pattern HEADING = Pattern.compile("(?m)^\\s*Art\\.\\s*(\\d+(?:-[A-Z])?)");

    // "art. 75", "Art. 75, III", "artigo 44-A", "article 6º"
    private static final Pattern REFERENCE = Pattern.compile("(?i)\\bart(?:\\.|igo|icle)?\\s*(\\d+(?:-[A-Z])?)");

    static RetrievedSources of(List<Document> documents) {
        Set<String> contracts = new HashSet<>();
        Set<String> articles = new HashSet<>();
        for (Document document : documents) {
            if (document.getMetadata().get("numeroControlePNCP") instanceof String number) {
                contracts.add(number);
            }
            else if ("lei-14133".equals(document.getMetadata().get("source")) && document.getText() != null) {
                Matcher m = HEADING.matcher(document.getText());
                while (m.find()) {
                    articles.add(m.group(1).toUpperCase());
                }
            }
        }
        return new RetrievedSources(contracts, articles);
    }

    boolean contains(Citation citation) {
        String cited = citation.document() + " " + citation.reference();
        if (contracts.stream().anyMatch(cited::contains)) {
            return true;
        }
        if (!citation.document().contains("14.133")) {
            return false;
        }
        Matcher m = REFERENCE.matcher(citation.reference());
        boolean found = false;
        while (m.find()) {
            if (!articles.contains(m.group(1).toUpperCase())) {
                return false;
            }
            found = true;
        }
        return found;
    }
}
