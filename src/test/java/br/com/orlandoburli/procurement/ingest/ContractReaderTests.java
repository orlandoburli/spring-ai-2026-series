package br.com.orlandoburli.procurement.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import tools.jackson.databind.json.JsonMapper;

class ContractReaderTests {

    private final ContractReader reader = new ContractReader(JsonMapper.builder().build());

    private List<Document> read() throws IOException {
        return reader.read(Path.of("src/test/resources/pncp/sample.ndjson"))
            .stream()
            .map(ContractReader::toDocument)
            .toList();
    }

    @Test
    void writesALabelledTextAndTypedMetadata() throws IOException {
        Document contract = read().getFirst();

        assertThat(contract.getText()).contains(
            "Contrato 00000000000100-2-000001/2026",
            "Órgão: Município de Exemplo (CNPJ 00000000000100), Cuiabá/MT",
            "Valor global: R$ 1234567.50",
            "Assinatura: 2026-11-03");
        assertThat(contract.getMetadata())
            .containsEntry("source", "pncp")
            .containsEntry("uf", "MT")
            .containsEntry("valorGlobal", 1234567.5)
            .containsEntry("dataAssinatura", "2026-11-03")
            .containsEntry("dataAssinaturaDia", java.time.LocalDate.parse("2026-11-03").toEpochDay());
    }

    @Test
    void acceptsTheFieldsPncpLeavesEmpty() throws IOException {
        Document contract = read().getLast();

        assertThat(contract.getText()).contains("Fornecedor: não informado", "Objeto: não informado");
        assertThat(contract.getMetadata()).doesNotContainKeys("uf", "valorGlobal", "dataAssinatura");
    }
}
