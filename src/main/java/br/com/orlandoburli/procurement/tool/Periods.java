package br.com.orlandoburli.procurement.tool;

import java.time.LocalDate;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import br.com.orlandoburli.procurement.model.tool.ToolError;

/** The rules every tool applies to its arguments. */
public final class Periods {

    private Periods() {
    }

    /** Why the period cannot be used, or null. */
    public static @Nullable ToolError problem(@Nullable LocalDate from, @Nullable LocalDate to) {
        if (from == null || to == null) {
            return new ToolError("give both dates of the period, as yyyy-MM-dd");
        }
        if (to.isBefore(from)) {
            return new ToolError("the period ends before it starts");
        }
        if (to.isAfter(from.plusYears(1).minusDays(1))) {
            return new ToolError("use a period of at most 12 months");
        }
        return null;
    }

    /** A CNPJ or CPF without punctuation. A CNPJ may have letters since 2026. */
    public static String document(@Nullable String number) {
        return number == null ? "" : number.replaceAll("[^0-9A-Za-z]", "").toUpperCase(Locale.ROOT);
    }
}
