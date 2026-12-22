package br.com.orlandoburli.procurement.component.ingest;

import static br.com.orlandoburli.procurement.component.ingest.StableIds.stableId;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.ingest.Norm;
import br.com.orlandoburli.procurement.model.ingest.ValuesAnnex;

/** The annex of the yearly values decree, one document per row. */
@Component
public class ValuesTableReader {

    private static final Pattern DECREE_YEAR = Pattern.compile("/(\\d{4})$");
    // "Art. 75, caput, inciso I", "Art. 184-A"
    private static final Pattern ARTICLE = Pattern.compile("^Art\\.\\s*(\\d+)(?:º|°)?(?:-([A-Z]))?");

    private final ValuesAnnexExtractor extractor;

    public ValuesTableReader(ValuesAnnexExtractor extractor) {
        this.extractor = extractor;
    }

    public List<Document> read(Path pdf, Norm decree, Norm law) throws IOException {
        ValuesAnnex annex = extractor.extract(pdf);
        if (annex.provisions().isEmpty() || annex.provisions().size() != annex.values().size()) {
            throw new IllegalStateException("%s: %d provisions and %d values; is this the annex of the values decree?"
                .formatted(pdf, annex.provisions().size(), annex.values().size()));
        }
        int appliesFrom = appliesFrom(decree);
        List<Document> rows = new ArrayList<>();
        for (int i = 0; i < annex.provisions().size(); i++) {
            String provision = annex.provisions().get(i).replaceFirst("^Art\\.", "art.");
            rows.add(Document.builder()
                .id(stableId(decree.id(), provision))
                .text("%s, %s: valor atualizado para %d pelo %s: %s"
                    .formatted(law.title(), provision, appliesFrom, decree.title(), annex.values().get(i)))
                .metadata(metadata(pdf, decree, annex.provisions().get(i), provision))
                .build());
        }
        return rows;
    }

    /** A decree signed in December applies from the next January. */
    private static int appliesFrom(Norm decree) {
        Matcher year = DECREE_YEAR.matcher(decree.title());
        if (!year.find()) {
            throw new IllegalStateException("The title of " + decree.id() + " must end in the year");
        }
        return Integer.parseInt(year.group(1)) + 1;
    }

    private static Map<String, Object> metadata(Path pdf, Norm decree, String cell, String provision) {
        Matcher article = ARTICLE.matcher(cell);
        if (!article.find()) {
            throw new IllegalStateException(pdf + ": not a provision of the law: " + cell);
        }
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "norm");
        metadata.put("norm", decree.id());
        metadata.put("type", decree.type().name());
        metadata.put("title", decree.title());
        metadata.put("targetArticle", Integer.parseInt(article.group(1)));
        if (article.group(2) != null) {
            metadata.put("targetSuffix", article.group(2));
        }
        metadata.put("provision", provision);
        return metadata;
    }
}
