package br.com.orlandoburli.procurement.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

import br.com.orlandoburli.procurement.model.ingest.Norm;

/** The norms the assistant knows: {@code procurement.norms.items}. */
@ConfigurationProperties("procurement.norms")
public record NormsProperties(List<Norm> items) {

    public Norm require(String id) {
        return items.stream()
            .filter(norm -> norm.id().equals(id))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No norm " + id + " in procurement.norms"));
    }
}
