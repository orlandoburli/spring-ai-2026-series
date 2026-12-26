package br.com.orlandoburli.procurement.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import br.com.orlandoburli.procurement.component.ratelimit.Allowance;
import br.com.orlandoburli.procurement.component.security.CurrentClient;
import br.com.orlandoburli.procurement.component.cost.CostLedger;
import br.com.orlandoburli.procurement.component.cost.QuestionReport;
import br.com.orlandoburli.procurement.config.BudgetProperties;
import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.controller.AskController;
import br.com.orlandoburli.procurement.dao.SpendDao;
import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.Answered;
import br.com.orlandoburli.procurement.model.chat.Citation;
import br.com.orlandoburli.procurement.model.chat.Confidence;

class ApiVersionTests {

    private static final Answer ANSWER = new Answer("Yes.",
            List.of(new Citation("Law 14.133/2021", "art. 75")), Confidence.HIGH, null);

    private final AnswerService answers = mock(AnswerService.class);

    @Test
    void versionOneKeepsTheShapeOfPartEight() throws Exception {
        when(answers.answer(any(), any(), any())).thenReturn(new Answered("s", ANSWER));
        mvc(Meters.open()).perform(get("/answer").param("q", "?"))
            .andExpect(status().isOk())
            .andExpect(content().json("""
                {"text":"Yes.","citations":[{"document":"Law 14.133/2021","reference":"art. 75"}],
                 "confidence":"HIGH","caveat":null}""", JsonCompareMode.STRICT));
    }

    @Test
    void versionTwoAddsStatusAndUsage() throws Exception {
        when(answers.answer(any(), any(), any())).thenReturn(new Answered("s", ANSWER));
        mvc(Meters.open()).perform(get("/answer").param("q", "?").header("API-Version", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.answer").value("Yes."))
            .andExpect(jsonPath("$.status").value("ANSWERED"))
            .andExpect(jsonPath("$.usage.costUsd").value(0));
    }

    @Test
    void anUnknownVersionIsRefused() throws Exception {
        mvc(Meters.open()).perform(get("/answer").param("q", "?").header("API-Version", "7"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void aSpentBudgetIs429AndNoModelIsCalled() throws Exception {
        var spend = mock(SpendDao.class);
        when(spend.spentOn(any(LocalDate.class))).thenReturn(new BigDecimal("1.00"));
        var budget = new BudgetService(spend, new BudgetProperties(BigDecimal.ONE), new SimpleMeterRegistry());
        mvc(new QuestionMeter(budget, new CostLedger(), mock(QuestionReport.class), new CurrentClient(), mock(Allowance.class)))
            .perform(get("/answer").param("q", "?"))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.detail").value("The daily budget for model calls is spent. "
                    + "Try again tomorrow (UTC)."));
        verifyNoInteractions(answers);
    }

    private MockMvc mvc(QuestionMeter meter) {
        return WebFixture.mvc(new AskController(new AskService(answers, mock(DecisionService.class), meter),
                new ModelProperties("m", Set.of())));
    }
}
