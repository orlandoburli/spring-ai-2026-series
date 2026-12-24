package br.com.orlandoburli.procurement.component.rag;

import java.util.Map;
import org.springframework.ai.document.Document;

/** How the question files name a document: {@code pncp/<number>} or {@code <norm>/art-<n>}. */
public final class DocumentKeys {

    private DocumentKeys() {
    }

    public static String of(Document document) {
        Map<String, Object> metadata = document.getMetadata();
        if (metadata.get("controlNumber") instanceof String number) {
            return "pncp/" + number;
        }
        if (metadata.get("provision") instanceof String provision) {
            return metadata.get("norm") + "/" + provision;
        }
        Object suffix = metadata.get("suffix");
        return metadata.get("norm") + "/art-" + metadata.get("article") + (suffix == null ? "" : "-" + suffix);
    }
}
