package br.com.orlandoburli.procurement.component.rag;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

class RrfTests {

    @Test
    void ranksADocumentFoundByBothSearchesFirst() {
        List<Document> fused = Rrf.fuse(List.of(List.of(doc("a"), doc("b")), List.of(doc("c"), doc("b"))), 60, 2);

        assertThat(fused).extracting(Document::getId).containsExactly("b", "a");
        assertThat(fused.getFirst().getScore()).isEqualTo(2.0 / 62);
    }

    private static Document doc(String id) {
        return Document.builder().id(id).text(id).build();
    }
}
