package br.com.orlandoburli.procurement.component.ingest;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** The same source and key always give the same id, so a second run replaces rows. */
public final class StableIds {

    private StableIds() {
    }

    public static String stableId(String source, String key) {
        return UUID.nameUUIDFromBytes((source + ":" + key).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
