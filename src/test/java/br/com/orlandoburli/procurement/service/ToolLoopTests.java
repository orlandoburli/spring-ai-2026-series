package br.com.orlandoburli.procurement.service;

import static br.com.orlandoburli.procurement.service.ToolLoopFixture.call;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.model.tool.ToolCallingManager;

import br.com.orlandoburli.procurement.exception.InvalidAnswerException;
import br.com.orlandoburli.procurement.exception.ToolLimitException;
import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.AnswerOutcome;
import br.com.orlandoburli.procurement.model.chat.Answered;
import br.com.orlandoburli.procurement.model.chat.Confidence;

/** The tool loop, with a stub model. */
class ToolLoopTests {

    private static final String PERIOD = """
        {"period":{"agencyCnpj":"03533064000146","from":"2026-11-01","to":"2026-11-30"}}""";

    private static final String COUNTED = """
        {"text":"There were 30 contracts.","confidence":"HIGH","citations":[
          {"document":"TOOL","reference":"agencyTotals(03533064000146, 2026-11-01, 2026-11-30)"}]}""";

    private final ToolLoopFixture app = new ToolLoopFixture();

    @Test
    void searchesOnceAndStoresTheToolCallsWithTheTurn() {
        ScriptedChatModel model = new ScriptedChatModel(call("agencyTotals", PERIOD), call("agencyTotals", PERIOD),
                new AssistantMessage(COUNTED));

        AnswerOutcome outcome = app.service(model, ToolCallingManager.builder().build()).answer("How many?", "m", "s1");

        assertThat(outcome).isInstanceOf(Answered.class);
        assertThat(model.prompts).hasSize(3);
        assertThat(app.searches).hasValue(1);
        assertThat(app.sessions.getActiveMessages("s1")).extracting(Message::getMessageType)
            .containsExactly(MessageType.USER, MessageType.ASSISTANT, MessageType.TOOL, MessageType.ASSISTANT,
                    MessageType.TOOL, MessageType.ASSISTANT);
    }

    @Test
    void rejectsAToolCitationWhenTheToolDidNotRun() {
        ScriptedChatModel model = new ScriptedChatModel(new AssistantMessage(COUNTED), new AssistantMessage(COUNTED));

        assertThatThrownBy(() -> app.service(model, ToolCallingManager.builder().build())
            .answer("How many?", "m", "s1"))
            .isInstanceOf(InvalidAnswerException.class)
            .hasMessageContaining("is not in the documents provided");
    }

    @Test
    void removesACitationOfAToolCalledInAnEarlierTurn() {
        ScriptedChatModel model = new ScriptedChatModel(call("agencyTotals", PERIOD), new AssistantMessage(COUNTED),
                new AssistantMessage(COUNTED), new AssistantMessage(COUNTED));
        AnswerService service = app.service(model, ToolCallingManager.builder().build());
        service.answer("How many?", "m", "s1");

        Answer repeated = ((Answered) service.answer("How many?", "m", "s1")).answer();

        assertThat(repeated.citations()).isEmpty();
        assertThat(repeated.confidence()).isEqualTo(Confidence.LOW);
        assertThat(model.prompts).hasSize(4);
    }

    @Test
    void stopsAtTheToolCallLimitAndStoresNothing() {
        ScriptedChatModel model = new ScriptedChatModel(call("agencyTotals", PERIOD), call("agencyTotals", PERIOD));
        ToolCallingManager manager = ToolCallingManager.builder().maxTotalToolCalls(1).build();

        assertThatThrownBy(() -> app.service(model, manager).answer("How many?", "m", "s1"))
            .isInstanceOf(ToolLimitException.class);
        assertThat(app.sessions.getActiveMessages("s1")).isEmpty();
    }
}
