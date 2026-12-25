package br.com.orlandoburli.procurement.model.cost;

/** A result, and what it took to get it. */
public record Metered<T>(T result, QuestionUsage usage, boolean degraded) {
}
