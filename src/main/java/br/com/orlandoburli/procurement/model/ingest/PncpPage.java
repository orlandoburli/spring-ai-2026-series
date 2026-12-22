package br.com.orlandoburli.procurement.model.ingest;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/** One page of GET /v1/contratos. */
public record PncpPage(List<PncpContract> data, @JsonProperty("paginasRestantes") int pagesLeft) {
}
