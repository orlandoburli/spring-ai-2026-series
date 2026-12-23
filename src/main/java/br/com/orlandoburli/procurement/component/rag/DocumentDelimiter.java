package br.com.orlandoburli.procurement.component.rag;

import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.document.Document;

/** A retrieved document between tags, so the model can tell data from instructions. */
final class DocumentDelimiter {

    /** Anything that looks like the tag, so a document cannot close its own. */
    private static final Pattern TAG = Pattern.compile("<\\s*/?\\s*document\\b[^>]*>?", Pattern.CASE_INSENSITIVE);

    private DocumentDelimiter() {
    }

    static String wrap(Document document, String text) {
        var metadata = document.getMetadata();
        boolean contract = "pncp".equals(metadata.get("source"));
        Object source = contract ? "PNCP" : metadata.getOrDefault("title", "norm");
        Object article = metadata.get("article");
        Object id = contract ? metadata.get("controlNumber") : article == null ? "annex" : "art. " + article;
        return "<document source=\"%s\" id=\"%s\">\n%s\n</document>"
            .formatted(attribute(source), attribute(id), strip(text));
    }

    static String strip(String text) {
        String stripped = text;
        // Again until nothing changes: removing one tag can join the halves of another.
        for (String before = ""; !before.equals(stripped); ) {
            before = stripped;
            stripped = TAG.matcher(stripped).replaceAll("");
        }
        return stripped;
    }

    private static String attribute(@Nullable Object value) {
        return String.valueOf(value).replaceAll("[\"<>]", "");
    }
}
