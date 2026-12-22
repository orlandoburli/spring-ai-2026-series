package br.com.orlandoburli.procurement.model.ingest;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** The fields of a PNCP contract the assistant uses. The record skips all the others. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PncpContract(
    @JsonProperty("numeroControlePNCP") String controlNumber,
    @JsonProperty("orgaoEntidade") PncpAgency agency,
    @JsonProperty("unidadeOrgao") @Nullable PncpUnit unit,
    @JsonProperty("niFornecedor") @Nullable String supplierTaxId,
    @JsonProperty("nomeRazaoSocialFornecedor") @Nullable String supplierName,
    @JsonProperty("objetoContrato") @Nullable String subject,
    @JsonProperty("valorGlobal") @Nullable BigDecimal totalValue,
    @JsonProperty("dataAssinatura") @Nullable LocalDate signedOn) {
}
