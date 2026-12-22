package br.com.orlandoburli.procurement.model.rag;

import org.jspecify.annotations.Nullable;

public record ArticleRef(int number, @Nullable String suffix) {
}
