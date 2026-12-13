package br.com.orlandoburli.procurement.chat;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.ai.document.Document;

/**
 * What the model was given, and therefore what it may cite.
 *
 * @param contracts control numbers
 * @param norms the articles retrieved of each norm, by the norm's number, such as 14.133/2021
 */
record RetrievedSources(Set<String> contracts, Map<String, Set<String>> norms) {

    // A heading inside an article document. Article 178 carries several (337-E to 337-P).
    private static final Pattern HEADING = Pattern.compile("(?m)^\\s*Art\\.\\s*(\\d+(?:-[A-Z])?)");

    // "art. 75", "Art. 75, III", "artigo 44-A", "article 6º"
    private static final Pattern REFERENCE = Pattern.compile("(?i)\\bart(?:\\.|igo|icle)?\\s*(\\d+(?:-[A-Z])?)");

    // The part of a norm's title that names it, however the model writes the rest.
    private static final Pattern NORM_NUMBER = Pattern.compile("[\\d.]+/\\d{4}");

    static RetrievedSources of(List<Document> documents) {
        Set<String> contracts = new HashSet<>();
        Map<String, Set<String>> norms = new HashMap<>();
        for (Document document : documents) {
            var metadata = document.getMetadata();
            if (metadata.get("numeroControlePNCP") instanceof String number) {
                contracts.add(number);
                continue;
            }
            if (!(metadata.get("titulo") instanceof String title) || document.getText() == null) {
                continue;
            }
            Matcher number = NORM_NUMBER.matcher(title);
            if (!number.find()) {
                continue;
            }
            Set<String> articles = norms.computeIfAbsent(number.group(), key -> new HashSet<>());
            Matcher m = HEADING.matcher(document.getText());
            while (m.find()) {
                articles.add(m.group(1).toUpperCase());
            }
            // A row of the values decree stands for the article of the law it updates.
            if (metadata.get("artigoAlvo") instanceof Number target) {
                String suffix = metadata.get("sufixoAlvo") instanceof String s ? "-" + s : "";
                articles.add(target.intValue() + suffix);
            }
        }
        return new RetrievedSources(contracts, norms);
    }

    boolean contains(Citation citation) {
        String cited = citation.document() + " " + citation.reference();
        if (contracts.stream().anyMatch(cited::contains)) {
            return true;
        }
        Matcher number = NORM_NUMBER.matcher(citation.document());
        Set<String> articles = number.find() ? norms.get(number.group()) : null;
        if (articles == null) {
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
