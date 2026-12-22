package br.com.orlandoburli.procurement.component.answer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import br.com.orlandoburli.procurement.model.chat.Citation;
import br.com.orlandoburli.procurement.model.chat.RetrievedSources;

class CitationMatcherTests {

    private final CitationMatcher matcher = new CitationMatcher();

    private final RetrievedSources sources = new DocumentSources().of(List.of(
            document("Lei 14.133/2021\nArt. 75. É dispensável a licitação:", Map.of("title", "Lei 14.133/2021")),
            document("Decreto 11.462/2023\nArt. 5º O procedimento", Map.of("title", "Decreto 11.462/2023")),
            document("Lei 14.133/2021, art. 184-A: valor atualizado",
                    Map.of("title", "Decreto 12.807/2025", "targetArticle", 184, "targetSuffix", "A")),
            document("Contrato x", Map.of("controlNumber", "00394460000141-2-000123/2026"))));

    @Test
    void acceptsAnArticleOnlyFromTheNormThatWasRetrieved() {
        assertThat(matcher.matches(new Citation("Lei 14.133/2021", "art. 75, II"), sources)).isTrue();
        assertThat(matcher.matches(new Citation("Lei nº 14.133/2021", "artigo 75"), sources)).isTrue();
        assertThat(matcher.matches(new Citation("Decreto 11.462/2023", "art. 5º"), sources)).isTrue();
        assertThat(matcher.matches(new Citation("Lei 14.133/2021", "art. 5"), sources)).isFalse();
        assertThat(matcher.matches(new Citation("Decreto 11.462/2023", "art. 75"), sources)).isFalse();
        assertThat(matcher.matches(new Citation("Lei Complementar 123/2006", "art. 44"), sources)).isFalse();
    }

    @Test
    void acceptsAValuesRowForTheArticleItUpdates() {
        assertThat(matcher.matches(new Citation("Decreto 12.807/2025", "Anexo, art. 184-A"), sources)).isTrue();
        assertThat(matcher.matches(new Citation("Decreto 12.807/2025", "Anexo, art. 75"), sources)).isFalse();
    }

    @Test
    void acceptsAContractByItsControlNumber() {
        assertThat(matcher.matches(new Citation("PNCP", "00394460000141-2-000123/2026"), sources)).isTrue();
        assertThat(matcher.matches(new Citation("PNCP", "00394460000141-2-000999/2026"), sources)).isFalse();
    }

    private static Document document(String text, Map<String, Object> metadata) {
        return Document.builder().text(text).metadata(metadata).build();
    }
}
