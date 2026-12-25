package br.com.orlandoburli.procurement.eval;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import org.springframework.ai.chat.client.ChatClient;
import br.com.orlandoburli.procurement.component.answer.CitationMatcher;
import br.com.orlandoburli.procurement.component.answer.DocumentSources;
import br.com.orlandoburli.procurement.component.answer.ToolSources;
import br.com.orlandoburli.procurement.config.NormsProperties;
import br.com.orlandoburli.procurement.eval.check.CitedSources;
import br.com.orlandoburli.procurement.eval.check.HardChecks;
import br.com.orlandoburli.procurement.component.judge.AnswerJudge;
import br.com.orlandoburli.procurement.eval.run.CaseRunner;
import br.com.orlandoburli.procurement.eval.run.EvalCases;
import br.com.orlandoburli.procurement.eval.run.TurnCapture;
import br.com.orlandoburli.procurement.service.AnswerService;
import br.com.orlandoburli.procurement.service.ChatStreamService;
import br.com.orlandoburli.procurement.service.ContractLoader;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.SessionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import static org.assertj.core.api.Assertions.assertThat;

/** {@code make eval}: paid model calls, so it runs only through the Maven profile {@code eval}. */
class EvalSuite extends EvalContext {

    @MockitoSpyBean ChatModel model;
    @MockitoSpyBean DocumentSources documents;
    @MockitoSpyBean ToolSources tools;
    @Autowired AnswerService answers;
    @Autowired ChatStreamService chat;
    @Autowired SessionService sessions;
    @Autowired ContractLoader contracts;
    @Autowired CitationMatcher matcher;
    @Autowired NormsProperties norms;
    @Autowired MeterRegistry meters;

    @Test
    void evaluate() throws Exception {
        CorpusExtras.load(contracts);
        String answerModel = "deepseek-v4.1-flash";
        var capture = TurnCapture.listen(model, documents, tools);
        var samples = new JudgeSamples();
        var evaluation = new CaseEvaluation(
                new CaseRunner(answers, chat, sessions, model, capture, answerModel),
                new HardChecks(matcher, new CitedSources(norms)), new AnswerJudge(ChatClient.create(model), judgeModel()), samples);
        var started = Instant.now();
        long start = System.nanoTime();
        var results = CaseBatch.run(EvalCases.load(), evaluation);
        var outcome = new RunOutcome(results, answerModel, judgeModel(), capture.tokens(),
                (System.nanoTime() - start) / 1e9, EvalSpend.since(started, meters));
        assertThat(outcome.publish(samples)).as("see target/eval/report.md").isEmpty();
    }
}
