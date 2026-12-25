package br.com.orlandoburli.procurement.component.cost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.context.ApplicationEventPublisher;

import com.openai.core.ObjectMappers;
import com.openai.models.completions.CompletionUsage;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import br.com.orlandoburli.procurement.model.cost.CostReading;
import br.com.orlandoburli.procurement.model.cost.Stage;

class UsageReaderTests {

    private final UsageReader reader = new UsageReader();

    @Test
    void readsTheCostOfARecordedResponse() throws IOException {
        CostReading cost = reader.read(recorded("chat-usage.json")).orElseThrow();
        assertThat(cost.usd()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(cost.listUsd()).isEqualByComparingTo("0.00002731");
        assertThat(cost.billingSource()).isEqualTo("go-plus");
    }

    @Test
    void readsAChargeToTheBalance() throws IOException {
        CostReading cost = reader.read(recorded("chat-usage-balance.json")).orElseThrow();
        assertThat(cost.usd()).isEqualByComparingTo("0.00002731");
        assertThat(cost.billingSource()).isEqualTo("balance");
    }

    @Test
    void countsAResponseWithoutACostInsteadOfAddingZero() {
        var meters = new SimpleMeterRegistry();
        var recorder = new CostRecorder(reader, new CostLedger(), meters, mock(ApplicationEventPublisher.class));
        recorder.record("some-model", Stage.ANSWER, new DefaultUsage(10, 5));
        assertThat(meters.counter("procurement.cost.missing", "model", "some-model", "stage", "answer").count())
            .isOne();
        assertThat(meters.find("procurement.cost").counter()).isNull();
    }

    private Usage recorded(String file) throws IOException {
        try (InputStream json = getClass().getResourceAsStream("/opencode/" + file)) {
            CompletionUsage usage = ObjectMappers.jsonMapper().readValue(json, CompletionUsage.class);
            return new DefaultUsage(63, 38, 101, usage);
        }
    }
}
