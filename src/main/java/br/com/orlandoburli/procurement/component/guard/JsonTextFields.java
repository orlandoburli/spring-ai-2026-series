package br.com.orlandoburli.procurement.component.guard;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import org.jspecify.annotations.Nullable;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Rewrites the text fields of a JSON result. Numbers are not text, and are left as they are. */
public final class JsonTextFields {

    private static final JsonMapper JSON = JsonMapper.builder()
        .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
        .build();

    private JsonTextFields() {
    }

    /** The result with every text field passed through {@code rewrite}; plain text is one field. */
    public static String rewrite(String result, UnaryOperator<String> rewrite) {
        try {
            @Nullable Object json = JSON.readValue(result, Object.class);
            return JSON.writeValueAsString(walk(json, rewrite));
        }
        catch (JacksonException e) {
            return rewrite.apply(result);
        }
    }

    private static @Nullable Object walk(@Nullable Object json, UnaryOperator<String> rewrite) {
        if (json instanceof Map<?, ?> object) {
            Map<Object, @Nullable Object> screened = new LinkedHashMap<>();
            object.forEach((key, value) -> screened.put(key, walk(value, rewrite)));
            return screened;
        }
        if (json instanceof List<?> array) {
            return array.stream().map(value -> walk(value, rewrite)).toList();
        }
        return json instanceof String text ? rewrite.apply(text) : json;
    }
}
