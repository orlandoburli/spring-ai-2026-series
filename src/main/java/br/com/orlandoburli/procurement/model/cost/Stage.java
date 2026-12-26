package br.com.orlandoburli.procurement.model.cost;

import java.util.Locale;

/** The stage of a question that calls a model. Few values, so it can tag a metric. */
public enum Stage {

    INPUT_GUARD, COMPRESSION, REWRITE, FILTERS, EXPANSION, RERANK, ANSWER, JUDGE, EMBEDDING, WATCHER;

    public String key() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
