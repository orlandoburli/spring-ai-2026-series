package br.com.orlandoburli.procurement.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import com.openai.errors.BadRequestException;
import com.openai.errors.RateLimitException;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import br.com.orlandoburli.procurement.config.ResilienceConfiguration;
import br.com.orlandoburli.procurement.model.cost.Stage;

/** Retries around one model call, with the real Spring proxies. */
class ModelCallAdvisorTests {

    private final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();

    @AfterEach
    void close() {
        context.close();
    }

    @Test
    void aRateLimitAfterAToolCallDoesNotRunTheToolAgain() {
        var call = AssistantMessage.builder()
            .content("")
            .toolCalls(List.of(new AssistantMessage.ToolCall("1", "function", "refresh", "{}")))
            .build();
        var model = new FailingModel(call, mock(RateLimitException.class), new AssistantMessage("done"));
        var tools = new Refresher();
        assertThat(ask(model, tools)).isEqualTo("done");
        assertThat(model.calls.get()).isEqualTo(3);
        assertThat(tools.runs.get()).isOne();
    }

    @Test
    void aBadRequestFailsAtOnce() {
        BadRequestException bad = mock(BadRequestException.class);
        when(bad.getMessage()).thenReturn("bad schema");
        var model = new FailingModel(bad);
        assertThatThrownBy(() -> ask(model, new Refresher())).isSameAs(bad);
        assertThat(model.calls.get()).isOne();
    }

    private String ask(ChatModel model, Refresher tools) {
        context.register(ResilienceConfiguration.class, ModelCaller.class);
        context.registerBean(SimpleMeterRegistry.class);
        context.refresh();
        var advisor = new ModelCallAdvisor(context.getBean(ModelCaller.class), Stage.ANSWER,
                new StageOptions(Duration.ofSeconds(5), ""), null,
                mock(StreamCost.class));
        return ChatClient.builder(model)
            .defaultAdvisors(ToolCallingAdvisor.builder()
                .toolCallingManager(ToolCallingManager.builder().build())
                .build(), advisor)
            .build()
            .prompt()
            .user("refresh")
            .tools(tools)
            .call()
            .content();
    }
}
