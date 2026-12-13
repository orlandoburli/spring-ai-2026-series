package br.com.orlandoburli.procurement.ingest;

import static br.com.orlandoburli.procurement.ingest.StableIds.stableId;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/** One line of the worker's NDJSON files is one contract and becomes one document. */
@Component
class ContractReader {

    /** A contract's description is rarely this long; the embedding model has an input limit. */
    private static final int MAX_OBJECT_CHARS = 8_000;

    private final JsonMapper json;

    ContractReader(JsonMapper json) {
        this.json = json;
    }

    List<Document> read(Path ndjson) throws IOException {
        try (Stream<String> lines = Files.lines(ndjson)) {
            return lines.filter(line -> !line.isBlank())
                .map(line -> json.readValue(line, PncpContract.class))
                .map(ContractReader::toDocument)
                .toList();
        }
    }

    static Document toDocument(PncpContract c) {
        var orgao = c.orgaoEntidade();
        var unidade = c.unidadeOrgao();
        String city = unidade == null ? null : unidade.municipioNome();
        String uf = unidade == null ? null : unidade.ufSigla();
        String object = c.objetoContrato();
        if (object != null && object.length() > MAX_OBJECT_CHARS) {
            object = object.substring(0, MAX_OBJECT_CHARS);
        }

        String text = """
            Contrato %s
            Órgão: %s (CNPJ %s), %s/%s
            Fornecedor: %s
            Objeto: %s
            Valor global: %s
            Assinatura: %s""".formatted(
                c.numeroControlePNCP(),
                orgao.razaoSocial(), orgao.cnpj(), orUnknown(city), orUnknown(uf),
                orUnknown(c.nomeRazaoSocialFornecedor()),
                orUnknown(object),
                c.valorGlobal() == null ? "não informado" : "R$ " + c.valorGlobal().toPlainString(),
                orUnknown(c.dataAssinatura()));

        // Metadata values cannot be null, so a missing field has no key.
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "pncp");
        metadata.put("numeroControlePNCP", c.numeroControlePNCP());
        metadata.put("orgaoCnpj", orgao.cnpj());
        if (uf != null) {
            metadata.put("uf", uf);
        }
        if (c.valorGlobal() != null) {
            metadata.put("valorGlobal", c.valorGlobal().doubleValue());
        }
        if (c.dataAssinatura() != null) {
            metadata.put("dataAssinatura", c.dataAssinatura().toString());
            // Filters compare this number; comparing dates as text is fragile.
            metadata.put("dataAssinaturaDia", c.dataAssinatura().toEpochDay());
        }

        return Document.builder()
            .id(stableId("pncp", c.numeroControlePNCP()))
            .text(text)
            .metadata(metadata)
            .build();
    }

    private static String orUnknown(@Nullable Object value) {
        return value == null || value.toString().isBlank() ? "não informado" : value.toString();
    }
}
