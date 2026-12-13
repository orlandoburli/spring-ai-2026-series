package br.com.orlandoburli.procurement.ingest;

import static br.com.orlandoburli.procurement.ingest.StableIds.stableId;

import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripperByArea;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

/**
 * The annex of the yearly values decree, one document per row. The PDF is a page of the
 * official gazette cropped to the table, so only the crop box is read: first to find where
 * the value column starts, then each column on its own, because the cells wrap.
 */
@Component
class ValuesTableReader {

    private static final Pattern DECREE_YEAR = Pattern.compile("/(\\d{4})$");
    private static final Pattern VALUE = Pattern.compile("R\\$\\s*[\\d.]+,\\d{2}");
    // "Art. 75, caput, inciso I", "Art. 184-A"
    private static final Pattern ARTICLE = Pattern.compile("^Art\\.\\s*(\\d+)(?:º|°)?(?:-([A-Z]))?");

    List<Document> read(Path pdf, NormsProperties.Norm decree, NormsProperties.Norm law) throws IOException {
        List<String> provisions = new ArrayList<>();
        List<String> values = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            for (PDPage page : document.getPages()) {
                float width = page.getCropBox().getWidth();
                float height = page.getCropBox().getHeight();
                float column = valueColumn(page, width, height) - 1;
                PDFTextStripperByArea columns = new PDFTextStripperByArea();
                columns.setSortByPosition(true);
                columns.addRegion("left", new Rectangle2D.Float(0, 0, column, height));
                columns.addRegion("right", new Rectangle2D.Float(column, 0, width - column, height));
                columns.extractRegions(page);
                for (String cell : columns.getTextForRegion("left").split("(?=Art\\.)")) {
                    if (cell.startsWith("Art.")) {
                        // Some cells end in the dot leaders of the printed table.
                        provisions.add(cell.replaceAll("\\s+", " ").replaceAll("[\\s.]+$", "").strip());
                    }
                }
                Matcher m = VALUE.matcher(columns.getTextForRegion("right"));
                while (m.find()) {
                    values.add(m.group().replaceAll("R\\$\\s*", "R\\$ "));
                }
            }
        }
        if (provisions.isEmpty() || provisions.size() != values.size()) {
            throw new IllegalStateException("%s: %d provisions and %d values; is this the annex of the values decree?"
                .formatted(pdf, provisions.size(), values.size()));
        }

        // A decree signed in December applies from the next January.
        Matcher year = DECREE_YEAR.matcher(decree.title());
        if (!year.find()) {
            throw new IllegalStateException("The title of " + decree.id() + " must end in the year");
        }
        int appliesFrom = Integer.parseInt(year.group(1)) + 1;

        List<Document> rows = new ArrayList<>();
        for (int i = 0; i < provisions.size(); i++) {
            String provision = provisions.get(i).replaceFirst("^Art\\.", "art.");
            Matcher article = ARTICLE.matcher(provisions.get(i));
            if (!article.find()) {
                throw new IllegalStateException(pdf + ": not a provision of the law: " + provisions.get(i));
            }
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("source", "norma");
            metadata.put("norma", decree.id());
            metadata.put("tipo", decree.type().name());
            metadata.put("titulo", decree.title());
            metadata.put("artigoAlvo", Integer.parseInt(article.group(1)));
            if (article.group(2) != null) {
                metadata.put("sufixoAlvo", article.group(2));
            }
            metadata.put("dispositivo", provision);
            rows.add(Document.builder()
                .id(stableId(decree.id(), provision))
                .text("%s, %s: valor atualizado para %d pelo %s: %s"
                    .formatted(law.title(), provision, appliesFrom, decree.title(), values.get(i)))
                .metadata(metadata)
                .build());
        }
        return rows;
    }

    /** The leftmost "R$" on the page. */
    private static float valueColumn(PDPage page, float width, float height) throws IOException {
        float[] column = { Float.MAX_VALUE };
        PDFTextStripperByArea finder = new PDFTextStripperByArea() {
            @Override
            protected void writeString(String text, List<TextPosition> positions) throws IOException {
                int at = text.indexOf("R$");
                if (at >= 0 && at < positions.size()) {
                    column[0] = Math.min(column[0], positions.get(at).getXDirAdj());
                }
                super.writeString(text, positions);
            }
        };
        finder.setSortByPosition(true);
        finder.addRegion("page", new Rectangle2D.Float(0, 0, width, height));
        finder.extractRegions(page);
        return column[0] == Float.MAX_VALUE ? width : column[0];
    }
}
