package br.com.orlandoburli.procurement.component.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

/** A small page with the quirks of the real one: undeclared windows-1252, struck text, quoted articles. */
class ArticleSplitterTests {

    private static List<Document> split() throws IOException {
        Document law = new LawReader().read(Path.of("src/test/resources/law/sample.htm"));
        return new ArticleSplitter().apply(List.of(law));
    }

    @Test
    void makesOneDocumentPerArticleOfThisLaw() throws IOException {
        assertThat(split())
            .extracting(d -> d.getMetadata().get("article") + "" + d.getMetadata().getOrDefault("suffix", ""))
            .containsExactly("1", "2", "2A", "3", "4");
    }

    @Test
    void dropsRevokedWordingThePreambleAndTheSignature() throws IOException {
        assertThat(split()).noneSatisfy(d -> assertThat(d.getText())
            .containsAnyOf("revogada", "preâmbulo", "Brasília", "Fulano"));
    }

    @Test
    void keepsItemsAndQuotedArticlesInsideTheirArticle() throws IOException {
        List<Document> articles = split();

        assertThat(articles.get(0).getText())
            .isEqualTo("Art. 1º Esta Lei estabelece normas gerais de licitação.");
        assertThat(articles.get(1).getText()).contains("I - alienação de bens;");
        assertThat(articles.get(3).getText()).contains("Art. 337-E.", "Artigo de outra lei");
    }

    @Test
    void givesTheSameIdsOnEveryRun() throws IOException {
        assertThat(split()).extracting(Document::getId)
            .containsExactlyElementsOf(split().stream().map(Document::getId).toList())
            .doesNotHaveDuplicates();
    }
}
