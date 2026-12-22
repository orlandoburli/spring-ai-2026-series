package br.com.orlandoburli.procurement.component.answer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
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

    @Test
    void acceptsAToolCitationOnlyForACallThatReturnedDataInThisTurn() {
        String args = "{\"period\":{\"agencyCnpj\":\"03533064000146\",\"from\":\"2026-11-01\",\"to\":\"2026-11-30\"}}";
        RetrievedSources turn = new ToolSources().add(sources, exchange("agencyTotals", args, "{\"contracts\":30}"));

        assertThat(matcher.matches(new Citation("TOOL", "agencyTotals(03533064000146, 2026-11-01, 2026-11-30)"), turn))
            .isTrue();
        assertThat(matcher.matches(new Citation("TOOL", "agencyTotals(03533064000146, 2026-10-01, 2026-10-31)"), turn))
            .isFalse();
        assertThat(matcher.matches(new Citation("TOOL", "largestContracts(03533064000146, 2026-11-01, 2026-11-30)"), turn))
            .isFalse();
        assertThat(matcher.matches(new Citation("TOOL", "agencyTotals(03533064000146, 2026-11-01, 2026-11-30)"), sources))
            .isFalse();
    }

    @Test
    void doesNotAskForTheRowLimitInACitation() {
        RetrievedSources turn = new ToolSources().add(sources, exchange("largestContracts",
                "{\"from\":\"2026-11-01\",\"limit\":10}", "{\"contracts\":[]}"));

        assertThat(matcher.matches(new Citation("TOOL", "largestContracts(2026-11-01)"), turn)).isTrue();
    }

    @Test
    void doesNotAcceptACallThatWasRefused() {
        for (String result : List.of("{\"error\":\"use a period of at most 12 months\"}", "The user denied it")) {
            RetrievedSources turn = new ToolSources().add(sources, exchange("agencyTotals", "{\"from\":\"2024-01-01\"}", result));

            assertThat(matcher.matches(new Citation("TOOL", "agencyTotals(2024-01-01)"), turn)).isFalse();
        }
    }

    @Test
    void acceptsAContractAToolReturned() {
        RetrievedSources turn = new ToolSources().add(sources, exchange("largestContracts", "{}",
                "{\"contracts\":[{\"controlNumber\":\"03533064000146-2-000777/2026\"}]}"));

        assertThat(matcher.matches(new Citation("PNCP", "03533064000146-2-000777/2026"), turn)).isTrue();
    }

    private static List<Message> exchange(String tool, String arguments, String result) {
        return List.of(
                AssistantMessage.builder()
                    .content("")
                    .toolCalls(List.of(new AssistantMessage.ToolCall("1", "function", tool, arguments)))
                    .build(),
                ToolResponseMessage.builder()
                    .responses(List.of(new ToolResponseMessage.ToolResponse("1", tool, result)))
                    .build());
    }

    private static Document document(String text, Map<String, Object> metadata) {
        return Document.builder().text(text).metadata(metadata).build();
    }
}
