package br.com.orlandoburli.procurement.component.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import br.com.orlandoburli.procurement.model.ingest.ArticleRange;
import br.com.orlandoburli.procurement.model.ingest.Norm;
import br.com.orlandoburli.procurement.model.ingest.NormType;

/** A small page with the quirks of the real one: undeclared windows-1252, struck text, quoted articles. */
class ArticleSplitterTests {

    private static List<Document> split() throws IOException {
        return split(norm(null));
    }

    private static List<Document> split(Norm norm) throws IOException {
        Document page = new LawReader().read(Path.of("src/test/resources/law/sample.htm"), norm);
        return new ArticleSplitter().split(page, norm);
    }

    private static Norm norm(@Nullable ArticleRange articles) {
        return new Norm("law-14133", "Law 14.133/2021", NormType.LAW, "sample.htm", "-", articles, false);
    }

    @Test
    void keepsOnlyTheArticlesInTheRangeWithTheirSuffixes() throws IOException {
        assertThat(split(norm(new ArticleRange(2, 3))))
            .extracting(d -> d.getMetadata().get("article") + "" + d.getMetadata().getOrDefault("suffix", ""))
            .containsExactly("2", "2A", "3");
    }

    @Test
    void findsAHeadingThePageDoesNotStartOnANewLine() {
        Document page = Document.builder()
            .text("Art. 1º Um.\nRegra de transição Art. 2º Os processos, conforme o art. 1º.\nArt. 3º Três.")
            .build();

        assertThat(new ArticleSplitter().split(page, norm(null)))
            .extracting(d -> d.getMetadata().get("article"))
            .containsExactly(1, 2, 3);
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
            .isEqualTo("Law 14.133/2021\nArt. 1º Esta Lei estabelece normas gerais de licitação.");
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
