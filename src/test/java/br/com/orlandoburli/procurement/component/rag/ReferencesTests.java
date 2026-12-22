package br.com.orlandoburli.procurement.component.rag;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import br.com.orlandoburli.procurement.model.rag.ArticleRef;

class ReferencesTests {

    @Test
    void findsControlNumbers() {
        assertThat(References.controlNumbers("o contrato 00394460000141-2-000123/2026, de quanto é?"))
            .containsExactly("00394460000141-2-000123/2026");
        assertThat(References.controlNumbers("CNPJ 00394460000141 em 2026")).isEmpty();
    }

    @Test
    void findsArticleNumbers() {
        assertThat(References.articles("O que diz o art. 75? E o artigo 44-A e o Art 6º?"))
            .containsExactly(new ArticleRef(75, null), new ArticleRef(44, "A"),
                    new ArticleRef(6, null));
        assertThat(References.articles("partes do artesanato, 75 reais")).isEmpty();
    }
}
