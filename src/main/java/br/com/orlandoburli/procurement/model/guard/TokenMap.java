package br.com.orlandoburli.procurement.model.guard;

import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * The personal data of one request, each value behind a token such as [CPF_1]. It lives in
 * memory only: nothing here is stored or logged.
 */
public final class TokenMap {

    /** Key of the map in the advisor parameters and in the tool context. */
    public static final String KEY = "personalData";

    private final Map<String, String> values = new LinkedHashMap<>();
    private final Map<String, String> tokens = new LinkedHashMap<>();
    private final Map<String, Integer> counts = new LinkedHashMap<>();

    private final int first;

    public TokenMap() {
        this(0);
    }

    /** Numbers its tokens after {@code first}, so they cannot collide with tokens already handed out. */
    public TokenMap(int first) {
        this.first = first;
    }

    /** The token of a value; the same identity gets the same token. */
    public synchronized String token(String kind, String identity, String value) {
        return tokens.computeIfAbsent(kind + identity, key -> {
            String token = "[" + kind + "_" + (first + counts.merge(kind, 1, Integer::sum)) + "]";
            values.put(token, value);
            return token;
        });
    }

    public synchronized @Nullable String value(String token) {
        return values.get(token);
    }

    /** The text with every known token replaced by its real value. */
    public synchronized String restore(String text) {
        String restored = text;
        for (var entry : values.entrySet()) {
            restored = restored.replace(entry.getKey(), entry.getValue());
        }
        return restored;
    }
}
