package br.com.orlandoburli.procurement.component.rag;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import br.com.orlandoburli.procurement.model.rag.ArticleRef;

class ReferencesTests {

    @Test
    void findsControlNumbers() {
        assertThat(References.controlNumbers("how much is contract 00394460000141-2-000123/2026?"))
            .containsExactly("00394460000141-2-000123/2026");
        assertThat(References.controlNumbers("CNPJ 00394460000141 em 2026")).isEmpty();
    }

    @Test
    void findsArticleNumbers() {
        assertThat(References.articles("What does art. 75 say? And article 44-A and Art 6º?"))
            .containsExactly(new ArticleRef(75, null), new ArticleRef(44, "A"),
                    new ArticleRef(6, null));
        assertThat(References.articles("partes do artesanato, 75 reais")).isEmpty();
    }
}
