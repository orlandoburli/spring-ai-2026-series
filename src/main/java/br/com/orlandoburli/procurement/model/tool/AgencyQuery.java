package br.com.orlandoburli.procurement.model.tool;

import org.jspecify.annotations.Nullable;

public record AgencyQuery(String name, @Nullable String state) {
}
