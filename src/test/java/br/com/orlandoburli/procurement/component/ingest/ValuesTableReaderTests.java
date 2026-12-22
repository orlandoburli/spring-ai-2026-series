package br.com.orlandoburli.procurement.component.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.document.Document;

import br.com.orlandoburli.procurement.model.ingest.Norm;
import br.com.orlandoburli.procurement.model.ingest.NormType;

/** A page like the gazette's: other decrees around a table, and a crop box on the table. */
class ValuesTableReaderTests {

    @TempDir
    Path dir;

    @Test
    void makesOneDocumentPerRowOfTheCroppedTable() throws IOException {
        List<Document> rows = new ValuesTableReader(new ValuesAnnexExtractor()).read(annex(),
                norm("decree-12807-2025", "Decreto 12.807/2025"), norm("law-14133", "Lei 14.133/2021"));

        assertThat(rows).extracting(Document::getText).containsExactly(
                "Lei 14.133/2021, art. 75, caput, inciso II: valor atualizado para 2026 pelo Decreto 12.807/2025: R$ 65.492,11",
                "Lei 14.133/2021, art. 184-A: valor atualizado para 2026 pelo Decreto 12.807/2025: R$ 1.646.430,90");
        assertThat(rows.getLast().getMetadata())
            .containsEntry("source", "norm")
            .containsEntry("norm", "decree-12807-2025")
            .containsEntry("targetArticle", 184)
            .containsEntry("targetSuffix", "A");
    }

    private Path annex() throws IOException {
        Path pdf = dir.resolve("annex.pdf");
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            page.setCropBox(new PDRectangle(40, 300, 400, 200));
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                write(content, 50, 700, "Art. 1o Another decree on the same page, R$ 1,00");
                write(content, 60, 480, "DISPOSITIVO");
                write(content, 250, 480, "VALOR ATUALIZADO");
                write(content, 60, 450, "Art. 75, caput, inciso II . .");
                write(content, 250, 450, "R$ 65.492,11 (sessenta e cinco mil");
                write(content, 250, 438, "reais e onze centavos)");
                write(content, 60, 410, "Art. 184-A");
                write(content, 250, 410, "R$ 1.646.430,90 (um milhao)");
            }
            document.save(pdf.toFile());
        }
        return pdf;
    }

    private static void write(PDPageContentStream content, float x, float y, String text) throws IOException {
        content.beginText();
        content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 9);
        content.newLineAtOffset(x, y);
        content.showText(text);
        content.endText();
    }

    private static Norm norm(String id, String title) {
        return new Norm(id, title, NormType.DECREE, "-", "-", null, false);
    }
}
