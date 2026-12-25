package br.com.orlandoburli.procurement.service;

import static org.mockito.Mockito.mock;

import br.com.orlandoburli.procurement.component.cost.CostLedger;
import br.com.orlandoburli.procurement.component.cost.QuestionReport;

/** A meter with no budget and no database, for web tests. */
final class Meters {

    private Meters() {
    }

    static QuestionMeter open() {
        return new QuestionMeter(mock(BudgetService.class), new CostLedger(), mock(QuestionReport.class));
    }
}
