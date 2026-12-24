package br.com.orlandoburli.procurement.eval.model;

/** The metrics of the last release and the models that produced them. */
public record Baseline(String answerModel, String judgeModel, Metrics metrics) {
}
