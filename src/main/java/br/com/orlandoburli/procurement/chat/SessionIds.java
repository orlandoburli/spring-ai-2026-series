package br.com.orlandoburli.procurement.chat;

import java.util.UUID;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * The conversation a request belongs to, carried by a header. There is no login, so
 * whoever knows an id can continue that conversation: the ids we create are random.
 */
final class SessionIds {

    static final String HEADER = "X-Session-Id";

    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9._-]{1,128}");

    private SessionIds() {
    }

    /** The id the client sent, or a new one for a new conversation. */
    static String resolve(@Nullable String header) {
        if (header == null || header.isBlank()) {
            return UUID.randomUUID().toString();
        }
        if (!VALID.matcher(header).matches()) {
            throw new InvalidSessionIdException();
        }
        return header;
    }
}
