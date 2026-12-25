package br.com.orlandoburli.procurement.component.judge;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.ai.document.Document;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import br.com.orlandoburli.procurement.config.JudgeProperties;
import br.com.orlandoburli.procurement.model.chat.TurnLog;
import br.com.orlandoburli.procurement.model.judge.JudgeVerdict;
import br.com.orlandoburli.procurement.model.judge.SampledAnswer;

/** Grades a sample of real answers, after they were sent. */
@Component
@Profile("!worker")
public class AnswerSampler {

    private static final Log log = LogFactory.getLog(AnswerSampler.class);

    private final AnswerJudge judge;
    private final JudgeProperties properties;
    private final MeterRegistry meters;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public AnswerSampler(AnswerJudge judge, JudgeProperties properties, MeterRegistry meters) {
        this.judge = judge;
        this.properties = properties;
        this.meters = meters;
    }

    public void offer(String question, TurnLog seen, String answer) {
        if (ThreadLocalRandom.current().nextDouble() < properties.sampleRate()) {
            SampledAnswer sampled = SampledAnswers.of(question, seen, answer);
            executor.execute(() -> grade(sampled));
        }
    }

    private void grade(SampledAnswer sampled) {
        try {
            var request = new EvaluationRequest(sampled.question(),
                    sampled.evidence().stream().map(Document::new).toList(), sampled.answer());
            var verdict = (JudgeVerdict) Objects.requireNonNull(judge.evaluate(request).getMetadata().get(AnswerJudge.VERDICT));
            score("faithfulness", verdict.faithfulness());
            score("relevance", verdict.relevance());
            meters.counter("procurement.answer.judged", "passed", Boolean.toString(verdict.passes())).increment();
        }
        catch (RuntimeException e) {
            log.warn("Answer not judged: " + e.getClass().getSimpleName());
        }
    }

    private void score(String name, int value) {
        DistributionSummary.builder("procurement.answer." + name).register(meters).record(value);
    }

    @PreDestroy
    void close() {
        executor.shutdown();
    }
}
