package br.com.orlandoburli.procurement.chat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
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

    @Test
    void acceptsAToolCitationOnlyForACallThatReturnedDataInThisTurn() {
        String args = "{\"period\":{\"orgaoCnpj\":\"03533064000146\",\"de\":\"2026-11-01\",\"ate\":\"2026-11-30\"}}";
        RetrievedSources turn = sources.with(exchange("totaisDoOrgao", args, "{\"contratos\":30}"));

        assertThat(turn.contains(new Citation("TOOL", "totaisDoOrgao(03533064000146, 2026-11-01, 2026-11-30)")))
            .isTrue();
        assertThat(turn.contains(new Citation("TOOL", "totaisDoOrgao(03533064000146, 2026-10-01, 2026-10-31)")))
            .isFalse();
        assertThat(turn.contains(new Citation("TOOL", "maioresContratos(03533064000146, 2026-11-01, 2026-11-30)")))
            .isFalse();
        assertThat(sources.contains(new Citation("TOOL", "totaisDoOrgao(03533064000146, 2026-11-01, 2026-11-30)")))
            .isFalse();
    }

    @Test
    void doesNotAskForTheRowLimitInACitation() {
        RetrievedSources turn = sources.with(exchange("maioresContratos",
                "{\"de\":\"2026-11-01\",\"limite\":10}", "{\"contratos\":[]}"));

        assertThat(turn.contains(new Citation("TOOL", "maioresContratos(2026-11-01)"))).isTrue();
    }

    @Test
    void doesNotAcceptACallThatWasRefused() {
        for (String result : List.of("{\"erro\":\"use a period of at most 12 months\"}", "The user denied it")) {
            RetrievedSources turn = sources.with(exchange("totaisDoOrgao", "{\"de\":\"2024-01-01\"}", result));

            assertThat(turn.contains(new Citation("TOOL", "totaisDoOrgao(2024-01-01)"))).isFalse();
        }
    }

    @Test
    void acceptsAContractAToolReturned() {
        RetrievedSources turn = sources.with(exchange("maioresContratos", "{}",
                "{\"contratos\":[{\"numeroControlePNCP\":\"03533064000146-2-000777/2026\"}]}"));

        assertThat(turn.contains(new Citation("PNCP", "03533064000146-2-000777/2026"))).isTrue();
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
