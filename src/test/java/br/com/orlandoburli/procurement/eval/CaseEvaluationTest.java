package br.com.orlandoburli.procurement.eval;

import br.com.orlandoburli.procurement.eval.check.HardChecks;
import br.com.orlandoburli.procurement.component.judge.AnswerJudge;
import br.com.orlandoburli.procurement.eval.model.EvalCase;
import br.com.orlandoburli.procurement.eval.model.Observation;
import br.com.orlandoburli.procurement.eval.model.RunResult;
import br.com.orlandoburli.procurement.eval.run.CaseRunner;
import br.com.orlandoburli.procurement.exception.InvalidAnswerException;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CaseEvaluationTest {

    private final CaseRunner runner = mock(CaseRunner.class);
    private final EvalCase test = mock(EvalCase.class);
    private final CaseEvaluation evaluation = new CaseEvaluation(runner, mock(HardChecks.class),
            mock(AnswerJudge.class), mock(JudgeSamples.class));

    @Test
    void asksAgainOnceAfterAnUnreadableReply() {
        when(runner.run(test)).thenThrow(unreadable()).thenReturn(mock(Observation.class));

        RunResult result = evaluation.run(test);

        assertThat(result.hardFailures()).isEmpty();
        assertThat(result.retried()).isTrue();
    }

    @Test
    void failsWhenTheSecondReplyIsUnreadableToo() {
        when(runner.run(test)).thenThrow(unreadable());

        assertThat(evaluation.run(test).hardFailures()).hasSize(1);
        verify(runner, times(2)).run(test);
    }

    @Test
    void doesNotAskAgainWhenTheAnswerBrokeARule() {
        when(runner.run(test)).thenThrow(new InvalidAnswerException(List.of("an invented citation")));

        assertThat(evaluation.run(test).retried()).isFalse();
        verify(runner).run(test);
    }

    private static InvalidAnswerException unreadable() {
        return new InvalidAnswerException(List.of(InvalidAnswerException.UNREADABLE));
    }
}
