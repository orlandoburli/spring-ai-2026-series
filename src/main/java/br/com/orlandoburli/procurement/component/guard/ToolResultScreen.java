package br.com.orlandoburli.procurement.component.guard;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import org.jspecify.annotations.Nullable;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Looks at the text fields of a tool result before the model does. A field that carries
 * instructions is removed. Numbers are not text, and are left as the SQL computed them.
 */
public final class ToolResultScreen {

    static final String REMOVED = "[text removed: suspicious content]";

    private static final JsonMapper JSON = JsonMapper.builder()
        .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
        .build();

    private ToolResultScreen() {
    }

    /** The result with every text field screened and then passed through {@code redact}. */
    public static String screen(String result, UnaryOperator<String> redact) {
        try {
            @Nullable Object json = JSON.readValue(result, Object.class);
            return JSON.writeValueAsString(walk(json, redact));
        }
        catch (JacksonException e) {
            return field(result, redact);
        }
    }

    private static @Nullable Object walk(@Nullable Object json, UnaryOperator<String> redact) {
        if (json instanceof Map<?, ?> object) {
            Map<Object, @Nullable Object> screened = new LinkedHashMap<>();
            object.forEach((key, value) -> screened.put(key, walk(value, redact)));
            return screened;
        }
        if (json instanceof List<?> array) {
            return array.stream().map(value -> walk(value, redact)).toList();
        }
        return json instanceof String text ? field(text, redact) : json;
    }

    private static String field(String text, UnaryOperator<String> redact) {
        return InjectionPatterns.matches(text) ? REMOVED : redact.apply(text);
    }
}
