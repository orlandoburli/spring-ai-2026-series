package br.com.orlandoburli.procurement.component.ingest;

import static br.com.orlandoburli.procurement.component.ingest.StableIds.stableId;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.ingest.ArticleHeading;
import br.com.orlandoburli.procurement.model.ingest.Norm;

/**
 * One document per article, with its paragraphs and items, headed by the norm's title so that
 * art. 5 of the law and art. 5 of a decree stay apart. The preamble is dropped.
 */
@Component
public class ArticleSplitter {

    // "Art. 1º ", "Art. 10. ", "Art. 44-A. "
    private static final Pattern ARTICLE = Pattern.compile("(?m)^\\s*Art\\.\\s*(\\d+)(-[A-Z])?(?:º|°|\\.)");

    // The line with the place and date of signature, after the last article.
    private static final Pattern SIGNATURE = Pattern.compile("(?m)^\\s*Brasília,\\s*\\d");

    private static final int MAX_GAP = 10;

    // "Art. 38. Os", for a heading the page does not start on a new line.
    private static final String INLINE_ARTICLE = "Art\\.\\s*%d(?:º|°|\\.)\\s+(?=\\p{Lu})";

    public List<Document> split(Document page, Norm norm) {
        String text = page.getText() == null ? "" : page.getText();
        Matcher signature = SIGNATURE.matcher(text);
        if (signature.find()) {
            text = text.substring(0, signature.start());
        }
        List<ArticleHeading> headings = fillGaps(text, headings(text));
        List<Document> articles = new ArrayList<>();
        for (int i = 0; i < headings.size(); i++) {
            ArticleHeading heading = headings.get(i);
            var range = norm.articles();
            if (range != null && !range.contains(heading.number())) {
                continue;
            }
            int end = i + 1 < headings.size() ? headings.get(i + 1).start() : text.length();
            Map<String, Object> metadata = new LinkedHashMap<>(page.getMetadata());
            metadata.put("article", heading.number());
            if (!heading.suffix().isEmpty()) {
                metadata.put("suffix", heading.suffix().substring(1));
            }
            articles.add(Document.builder()
                .id(stableId(norm.id(), "art-" + heading.number() + heading.suffix()))
                .text(norm.title() + "\n" + text.substring(heading.start(), end).strip())
                .metadata(metadata)
                .build());
        }
        return articles;
    }

    /** A number missing from the sequence is searched for inside the article before the hole. */
    private static List<ArticleHeading> fillGaps(String text, List<ArticleHeading> headings) {
        List<ArticleHeading> filled = new ArrayList<>();
        for (ArticleHeading heading : headings) {
            if (!filled.isEmpty()) {
                ArticleHeading previous = filled.getLast();
                int from = previous.start() + 1;
                for (int missing = previous.number() + 1; missing < heading.number(); missing++) {
                    Matcher m = Pattern.compile(INLINE_ARTICLE.formatted(missing)).matcher(text);
                    if (m.region(from, heading.start()).find()) {
                        filled.add(new ArticleHeading(m.start(), missing, ""));
                        from = m.start() + 1;
                    }
                }
            }
            filled.add(heading);
        }
        return filled;
    }

    /**
     * Keeps only headings that continue the law's own numbering. Article 178 adds articles
     * 337-E to 337-P to the Penal Code, and other articles quote further laws: those stay
     * inside the article that mentions them.
     */
    private static List<ArticleHeading> headings(String text) {
        List<ArticleHeading> headings = new ArrayList<>();
        int last = 0;
        Matcher m = ARTICLE.matcher(text);
        while (m.find()) {
            int number = Integer.parseInt(m.group(1));
            String suffix = m.group(2) == null ? "" : m.group(2);
            boolean next = suffix.isEmpty()
                ? number > last && number <= last + MAX_GAP
                : number == last;
            if (next) {
                headings.add(new ArticleHeading(m.start(), number, suffix));
                last = number;
            }
        }
        return headings;
    }
}
