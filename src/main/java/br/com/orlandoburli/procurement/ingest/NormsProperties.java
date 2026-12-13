package br.com.orlandoburli.procurement.ingest;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** The norms the assistant knows: {@code procurement.norms.items}. */
@ConfigurationProperties("procurement.norms")
public record NormsProperties(List<Norm> items) {

    /**
     * @param title how the norm is named in citations
     * @param file where it is saved, under the data directory
     * @param url where {@code make law} downloads it
     * @param articles only these are ingested; null means all
     * @param valuesTable true for the yearly values decree, read row by row from its annex
     */
    public record Norm(String id, String title, NormType type, String file, String url,
            @Nullable Range articles, boolean valuesTable) {
    }

    public record Range(int from, int to) {

        boolean contains(int number) {
            return number >= from && number <= to;
        }
    }

    public Norm require(String id) {
        return items.stream()
            .filter(norm -> norm.id().equals(id))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No norm " + id + " in procurement.norms"));
    }
}
