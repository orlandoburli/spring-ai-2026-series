package br.com.orlandoburli.procurement.service;

/** Today's budget is spent: no model is called. */
public class BudgetExceededException extends RuntimeException {

    BudgetExceededException() {
        super("The daily budget for model calls is spent. Try again tomorrow (UTC).");
    }
}
