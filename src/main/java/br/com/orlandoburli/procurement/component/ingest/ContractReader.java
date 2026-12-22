package br.com.orlandoburli.procurement.component.ingest;

import static br.com.orlandoburli.procurement.component.ingest.StableIds.stableId;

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

import br.com.orlandoburli.procurement.model.ingest.PncpContract;

/** One line of the worker's NDJSON files is one contract and becomes one document. */
@Component
public class ContractReader {

    /** A contract's description is rarely this long; the embedding model has an input limit. */
    private static final int MAX_OBJECT_CHARS = 8_000;

    private final JsonMapper json;

    public ContractReader(JsonMapper json) {
        this.json = json;
    }

    public List<PncpContract> read(Path ndjson) throws IOException {
        try (Stream<String> lines = Files.lines(ndjson)) {
            return lines.filter(line -> !line.isBlank())
                .map(line -> json.readValue(line, PncpContract.class))
                .toList();
        }
    }

    public static Document toDocument(PncpContract c) {
        var agency = c.agency();
        var unit = c.unit();
        String city = unit == null ? null : unit.city();
        String state = unit == null ? null : unit.state();
        String object = c.subject();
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
                c.controlNumber(),
                agency.name(), agency.cnpj(), orUnknown(city), orUnknown(state),
                orUnknown(c.supplierName()),
                orUnknown(object),
                c.totalValue() == null ? "não informado" : "R$ " + c.totalValue().toPlainString(),
                orUnknown(c.signedOn()));

        // Metadata values cannot be null, so a missing field has no key.
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "pncp");
        metadata.put("controlNumber", c.controlNumber());
        metadata.put("agencyCnpj", agency.cnpj());
        if (state != null) {
            metadata.put("state", state);
        }
        if (c.totalValue() != null) {
            metadata.put("totalValue", c.totalValue().doubleValue());
        }
        if (c.signedOn() != null) {
            metadata.put("signedOn", c.signedOn().toString());
            // Filters compare this number; comparing dates as text is fragile.
            metadata.put("signedOnDay", c.signedOn().toEpochDay());
        }

        return Document.builder()
            .id(stableId("pncp", c.controlNumber()))
            .text(text)
            .metadata(metadata)
            .build();
    }

    private static String orUnknown(@Nullable Object value) {
        return value == null || value.toString().isBlank() ? "não informado" : value.toString();
    }
}
