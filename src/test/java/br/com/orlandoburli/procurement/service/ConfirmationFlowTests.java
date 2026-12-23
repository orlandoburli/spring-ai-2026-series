package br.com.orlandoburli.procurement.service;

import static br.com.orlandoburli.procurement.service.ToolLoopFixture.call;
import static br.com.orlandoburli.procurement.service.ToolLoopFixture.decide;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.test.web.servlet.MockMvc;

/** The pause before the refresh tool, and the decision that resumes it. */
class ConfirmationFlowTests {

    private static final String PERIOD = """
        {"period":{"agencyCnpj":"03533064000146","from":"2026-11-01","to":"2026-11-30"}}""";

    private static final String SCHEDULED = """
        {"text":"O download foi iniciado.","confidence":"LOW","citations":[]}""";

    private final ToolLoopFixture app = new ToolLoopFixture();

    @Test
    void pausesOnTheRefreshAndRunsItOnlyWhenAllowed() throws Exception {
        ScriptedChatModel model = model();
        MockMvc mvc = app.mvc(model);

        mvc.perform(get("/answer").param("q", "Download the contracts"))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.pendingId").value("p0"))
            .andExpect(jsonPath("$.calls[0].key").value("call-1"))
            .andExpect(jsonPath("$.calls[0].tool").value("refreshAgencyData"))
            .andExpect(jsonPath("$.calls[0].arguments.period.from").value("2026-11-01"));
        assertThat(app.scheduled).isEmpty();

        // A decision for another call, or none, changes nothing.
        decide(mvc, "[]").andExpect(status().isBadRequest());
        decide(mvc, "[{\"key\":\"other\",\"allow\":true}]").andExpect(status().isBadRequest());
        assertThat(app.pending.rows).hasSize(1);

        decide(mvc, "[{\"key\":\"call-1\",\"allow\":true}]")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.text").value("O download foi iniciado."));
        assertThat(app.scheduled).containsExactly("03533064000146 2026-11-01 2026-11-30");
        // The search does not run again, and the resumed request carries the result.
        assertThat(app.searches).hasValue(1);
        assertThat(results(model.prompts.get(1))).singleElement().asString().contains("job-1");

        decide(mvc, "[{\"key\":\"call-1\",\"allow\":true}]").andExpect(status().isNotFound());
    }

    @Test
    void tellsTheModelWhyACallWasDenied() throws Exception {
        ScriptedChatModel model = model();
        MockMvc mvc = app.mvc(model);
        mvc.perform(get("/answer").param("q", "Download the contracts")).andExpect(status().isAccepted());

        decide(mvc, "[{\"key\":\"call-1\",\"allow\":false,\"message\":\"not now\"}]")
            .andExpect(status().isOk());

        assertThat(app.scheduled).isEmpty();
        assertThat(results(model.prompts.get(1))).containsExactly("not now");
    }

    private static ScriptedChatModel model() {
        return new ScriptedChatModel(call("refreshAgencyData", PERIOD), new AssistantMessage(SCHEDULED));
    }

    private static List<String> results(Prompt prompt) {
        return prompt.getInstructions()
            .stream()
            .filter(ToolResponseMessage.class::isInstance)
            .flatMap(message -> ((ToolResponseMessage) message).getResponses().stream())
            .map(ToolResponseMessage.ToolResponse::responseData)
            .toList();
    }
}
