package br.com.orlandoburli.procurement.eval;

import org.springframework.ai.chat.client.ChatClient;
import br.com.orlandoburli.procurement.component.judge.AnswerJudge;
import br.com.orlandoburli.procurement.eval.judge.JudgeLabel;
import br.com.orlandoburli.procurement.eval.judge.JudgeLabels;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.beans.factory.annotation.Autowired;
import static org.assertj.core.api.Assertions.assertThat;

/** {@code make judge-check}: before a judge may gate a release, it has to agree with a person. */
@EnabledIfSystemProperty(named = "judge.check", matches = "true")
class JudgeCheck extends EvalContext {

    private static final double ENOUGH = 0.85;

    @Autowired ChatModel model;

    @Test
    void agreement() throws Exception {
        var judge = new AnswerJudge(ChatClient.create(model), judgeModel());
        List<JudgeLabel> labels = JudgeLabels.load();
        long agreed = labels.stream().filter(label -> agrees(judge, label)).count();
        System.out.println("Judge " + judgeModel() + " agrees with " + agreed + " of " + labels.size() + " labels");
        assertThat((double) agreed / labels.size()).isGreaterThanOrEqualTo(ENOUGH);
    }

    private static boolean agrees(AnswerJudge judge, JudgeLabel label) {
        var evidence = label.evidence().stream().map(Document::new).toList();
        var response = judge.evaluate(new EvaluationRequest(label.question(), evidence, label.answer()));
        boolean agrees = response.isPass() == label.label().equals("good");
        if (!agrees) {
            System.out.println("  disagrees on " + label.id() + " (" + label.label() + "): " + response.getFeedback());
        }
        return agrees;
    }
}
