package br.com.orlandoburli.procurement.model.tool;

import org.jspecify.annotations.Nullable;

public record Agency(String cnpj, String name, @Nullable String state, long contractCount) {
}
