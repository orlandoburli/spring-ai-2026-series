package br.com.orlandoburli.procurement.model.ingest;

import org.jspecify.annotations.Nullable;

/**
 * @param title how the norm is named in citations
 * @param file where it is saved, under the data directory
 * @param url where {@code make law} downloads it
 * @param articles only these are ingested; null means all
 * @param valuesTable true for the yearly values decree, read row by row from its annex
 */
public record Norm(String id, String title, NormType type, String file, String url,
        @Nullable ArticleRange articles, boolean valuesTable) {
}
