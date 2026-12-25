package br.com.orlandoburli.procurement.model.cost;

/** One model call, priced by the provider. */
public record CallCost(String model, Stage stage, long inputTokens, long outputTokens, CostReading cost) {
}
