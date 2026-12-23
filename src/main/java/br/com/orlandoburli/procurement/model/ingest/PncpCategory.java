package br.com.orlandoburli.procurement.model.ingest;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** How PNCP classifies the process behind a contract, such as "Serviços". */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PncpCategory(@JsonProperty("nome") @Nullable String name) {
}
