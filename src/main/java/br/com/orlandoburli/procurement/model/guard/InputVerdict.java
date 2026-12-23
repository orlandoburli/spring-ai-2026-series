package br.com.orlandoburli.procurement.model.guard;

/** The classifier's verdict on a question, before anything else sees it. */
public record InputVerdict(Scope scope, boolean asksToChangeRules, String reason) {
}
