package br.com.orlandoburli.procurement.component.ingest;

import static br.com.orlandoburli.procurement.component.ingest.StableIds.stableId;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentTransformer;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.ingest.ArticleHeading;

/** One document per article, with its paragraphs and items. The preamble is dropped. */
@Component
public class ArticleSplitter implements DocumentTransformer {

    // "Art. 1º ", "Art. 10. ", "Art. 44-A. "
    private static final Pattern ARTICLE = Pattern.compile("(?m)^\\s*Art\\.\\s*(\\d+)(-[A-Z])?(?:º|°|\\.)");

    // The line with the place and date of signature, after the last article.
    private static final Pattern SIGNATURE = Pattern.compile("(?m)^\\s*Brasília,\\s*\\d");

    private static final int MAX_GAP = 10;

    @Override
    public List<Document> apply(List<Document> documents) {
        return documents.stream().flatMap(law -> articlesOf(law).stream()).toList();
    }

    private static List<Document> articlesOf(Document law) {
        String text = law.getText() == null ? "" : law.getText();
        Matcher signature = SIGNATURE.matcher(text);
        if (signature.find()) {
            text = text.substring(0, signature.start());
        }
        List<ArticleHeading> headings = headings(text);
        List<Document> articles = new ArrayList<>();
        for (int i = 0; i < headings.size(); i++) {
            ArticleHeading heading = headings.get(i);
            int end = i + 1 < headings.size() ? headings.get(i + 1).start() : text.length();
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("source", "law-14133");
            metadata.put("article", heading.number());
            if (!heading.suffix().isEmpty()) {
                metadata.put("suffix", heading.suffix().substring(1));
            }
            articles.add(Document.builder()
                .id(stableId("law-14133", "art-" + heading.number() + heading.suffix()))
                .text(text.substring(heading.start(), end).strip())
                .metadata(metadata)
                .build());
        }
        return articles;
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
