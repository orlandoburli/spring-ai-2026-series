package br.com.orlandoburli.procurement.chat;

import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** The default model and the models a request may ask for. */
@ConfigurationProperties("assistant.models")
record ModelProperties(String defaultModel, Set<String> allowed) {

    String resolve(@Nullable String requested) {
        if (requested == null || requested.equals(defaultModel)) {
            return defaultModel;
        }
        if (!allowed.contains(requested)) {
            throw new UnknownModelException(requested, allowed);
        }
        return requested;
    }
}
