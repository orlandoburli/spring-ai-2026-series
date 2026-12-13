package br.com.orlandoburli.procurement.chat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

class RetrievedSourcesTests {

    private final RetrievedSources sources = RetrievedSources.of(List.of(
            document("Lei 14.133/2021\nArt. 75. É dispensável a licitação:", Map.of("titulo", "Lei 14.133/2021")),
            document("Decreto 11.462/2023\nArt. 5º O procedimento", Map.of("titulo", "Decreto 11.462/2023")),
            document("Lei 14.133/2021, art. 184-A: valor atualizado",
                    Map.of("titulo", "Decreto 12.807/2025", "artigoAlvo", 184, "sufixoAlvo", "A")),
            document("Contrato x", Map.of("numeroControlePNCP", "00394460000141-2-000123/2026"))));

    @Test
    void acceptsAnArticleOnlyFromTheNormThatWasRetrieved() {
        assertThat(sources.contains(new Citation("Lei 14.133/2021", "art. 75, II"))).isTrue();
        assertThat(sources.contains(new Citation("Lei nº 14.133/2021", "artigo 75"))).isTrue();
        assertThat(sources.contains(new Citation("Decreto 11.462/2023", "art. 5º"))).isTrue();
        assertThat(sources.contains(new Citation("Lei 14.133/2021", "art. 5"))).isFalse();
        assertThat(sources.contains(new Citation("Decreto 11.462/2023", "art. 75"))).isFalse();
        assertThat(sources.contains(new Citation("Lei Complementar 123/2006", "art. 44"))).isFalse();
    }

    @Test
    void acceptsAValuesRowForTheArticleItUpdates() {
        assertThat(sources.contains(new Citation("Decreto 12.807/2025", "Anexo, art. 184-A"))).isTrue();
        assertThat(sources.contains(new Citation("Decreto 12.807/2025", "Anexo, art. 75"))).isFalse();
    }

    @Test
    void acceptsAContractByItsControlNumber() {
        assertThat(sources.contains(new Citation("PNCP", "00394460000141-2-000123/2026"))).isTrue();
        assertThat(sources.contains(new Citation("PNCP", "00394460000141-2-000999/2026"))).isFalse();
    }

    private static Document document(String text, Map<String, Object> metadata) {
        return Document.builder().text(text).metadata(metadata).build();
    }
}
