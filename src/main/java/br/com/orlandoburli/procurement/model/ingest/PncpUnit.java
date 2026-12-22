package br.com.orlandoburli.procurement.model.ingest;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PncpUnit(@JsonProperty("municipioNome") @Nullable String city, @JsonProperty("ufSigla") @Nullable String state) {
}
