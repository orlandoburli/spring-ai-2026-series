package br.com.orlandoburli.procurement.model.ingest;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PncpAgency(String cnpj, @JsonProperty("razaoSocial") String name) {
}
