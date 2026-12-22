package br.com.orlandoburli.procurement.config;

import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

import br.com.orlandoburli.procurement.exception.UnknownModelException;

/** The default model and the models a request may ask for. */
@ConfigurationProperties("assistant.models")
public record ModelProperties(String defaultModel, Set<String> allowed) {

    public String resolve(@Nullable String requested) {
        if (requested == null || requested.equals(defaultModel)) {
            return defaultModel;
        }
        if (!allowed.contains(requested)) {
            throw new UnknownModelException(requested, allowed);
        }
        return requested;
    }
}
