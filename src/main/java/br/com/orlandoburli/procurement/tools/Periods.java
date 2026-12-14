package br.com.orlandoburli.procurement.tools;

import java.time.LocalDate;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

/** The rules every tool applies to its arguments. */
final class Periods {

    private Periods() {
    }

    /** Why the period cannot be used, or null. */
    static @Nullable ToolError problem(@Nullable LocalDate de, @Nullable LocalDate ate) {
        if (de == null || ate == null) {
            return new ToolError("give both dates of the period, as yyyy-MM-dd");
        }
        if (ate.isBefore(de)) {
            return new ToolError("the period ends before it starts");
        }
        if (ate.isAfter(de.plusYears(1).minusDays(1))) {
            return new ToolError("use a period of at most 12 months");
        }
        return null;
    }

    /** A CNPJ or CPF without punctuation. A CNPJ may have letters since 2026. */
    static String document(@Nullable String number) {
        return number == null ? "" : number.replaceAll("[^0-9A-Za-z]", "").toUpperCase(Locale.ROOT);
    }
}
