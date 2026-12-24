package br.com.orlandoburli.procurement.eval.model;

/** The soft metrics: two percentages and two means of 1 to 5. */
public record Metrics(double retrieval, double facts, double faithfulness, double relevance) {
}
