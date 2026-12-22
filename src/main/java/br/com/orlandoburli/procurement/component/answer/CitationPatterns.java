package br.com.orlandoburli.procurement.component.answer;

import java.util.regex.Pattern;

/** How contracts, norms and articles are written in documents and citations. */
final class CitationPatterns {

    static final Pattern CONTROL_NUMBER = Pattern.compile("[0-9A-Z]{14}-\\d-\\d{6}/\\d{4}");

    // A heading inside an article document. Article 178 carries several (337-E to 337-P).
    static final Pattern HEADING = Pattern.compile("(?m)^\\s*Art\\.\\s*(\\d+(?:-[A-Z])?)");

    // "art. 75", "Art. 75, III", "artigo 44-A", "article 6º"
    static final Pattern REFERENCE = Pattern.compile("(?i)\\bart(?:\\.|igo|icle)?\\s*(\\d+(?:-[A-Z])?)");

    // The part of a norm's title that names it, however the model writes the rest.
    static final Pattern NORM_NUMBER = Pattern.compile("[\\d.]+/\\d{4}");

    private CitationPatterns() {
    }
}
