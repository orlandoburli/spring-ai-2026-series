package br.com.orlandoburli.procurement.model.ingest;

/** How many pages are left after the one loaded. */
public record LoadResult(int contracts, int pagesLeft) {
}
