package br.com.orlandoburli.procurement.model.tool;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/** One download. The number of contracts is known only when it is done. */
public record RefreshStatus(String jobId, String agencyCnpj, LocalDate from, LocalDate to, RefreshState state,
        @Nullable Integer contracts) {

    public RefreshStatus now(RefreshState next, @Nullable Integer loaded) {
        return new RefreshStatus(jobId, agencyCnpj, from, to, next, loaded);
    }
}
