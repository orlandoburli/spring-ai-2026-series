package br.com.orlandoburli.procurement.ingest;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** The fields of a PNCP contract the assistant uses. The record skips all the others. */
@JsonIgnoreProperties(ignoreUnknown = true)
record PncpContract(
    String numeroControlePNCP,
    Orgao orgaoEntidade,
    @Nullable Unidade unidadeOrgao,
    @Nullable String niFornecedor,
    @Nullable String nomeRazaoSocialFornecedor,
    @Nullable String objetoContrato,
    @Nullable BigDecimal valorGlobal,
    @Nullable LocalDate dataAssinatura) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Orgao(String cnpj, String razaoSocial) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Unidade(@Nullable String municipioNome, @Nullable String ufSigla) {
    }
}
