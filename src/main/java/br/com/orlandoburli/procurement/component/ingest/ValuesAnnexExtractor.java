package br.com.orlandoburli.procurement.component.ingest;

import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripperByArea;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.ingest.ValuesAnnex;

/**
 * Reads the PDF of the annex: a page of the official gazette cropped to the table, so only
 * the crop box is read. First to find where the value column starts, then each column on its
 * own, because the cells wrap.
 */
@Component
public class ValuesAnnexExtractor {

    private static final Pattern VALUE = Pattern.compile("R\\$\\s*[\\d.]+,\\d{2}");

    public ValuesAnnex extract(Path pdf) throws IOException {
        List<String> provisions = new ArrayList<>();
        List<String> values = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            for (PDPage page : document.getPages()) {
                read(page, provisions, values);
            }
        }
        return new ValuesAnnex(provisions, values);
    }

    private static void read(PDPage page, List<String> provisions, List<String> values) throws IOException {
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
