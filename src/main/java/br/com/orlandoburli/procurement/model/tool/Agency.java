package br.com.orlandoburli.procurement.model.tool;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Agency(String cnpj, String name, @Nullable String state, long contractCount) {
}
