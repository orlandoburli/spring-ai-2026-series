package br.com.orlandoburli.procurement.service;

import static br.com.orlandoburli.procurement.service.AnswerFixtures.BLANK_TEXT;
import static br.com.orlandoburli.procurement.service.AnswerFixtures.newSession;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.component.chat.SessionLock;
import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.exception.InvalidAnswerException;
import br.com.orlandoburli.procurement.model.chat.Answer;

/** When the service gives up, and what the client gets back. */
class AnswerLimitsTests {

    private final ConversationMemory memory = AnswerFixtures.memory(AnswerFixtures.sessions());
    private final SessionLock locks = new SessionLock();

    @Test
    void givesUpAfterTwoBusinessAttempts() {
        StubChatModel model = new StubChatModel(BLANK_TEXT, BLANK_TEXT);

        assertThatThrownBy(() -> service(model).answer("pergunta", "m", newSession()))
            .isInstanceOf(InvalidAnswerException.class)
            .hasMessageContaining("text must not be blank");
        assertThat(model.prompts).hasSize(2);
    }

    @Test
    void neverCallsTheModelMoreThanFourTimes() {
        StubChatModel model = new StubChatModel("not json", "not json", "not json", "not json");

        assertThatThrownBy(() -> service(model).answer("pergunta", "m", newSession()))
            .isInstanceOf(InvalidAnswerException.class);
        assertThat(model.prompts).hasSize(4);
    }

    @Test
    void onlyCaveatIsOptionalAndConfidenceIsAnEnum() {
        JsonNode schema = JsonMapper.shared().readTree(new BeanOutputConverter<>(Answer.class).getJsonSchema());

        assertThat(schema.get("required").valueStream().map(JsonNode::asString))
            .containsExactlyInAnyOrder("text", "citations", "confidence");
        assertThat(schema.at("/properties/confidence/enum").valueStream().map(JsonNode::asString))
            .containsExactly("HIGH", "MEDIUM", "LOW");
    }

    @Test
    void answersWith400ForAnUnknownModelAnd502ForAnInvalidAnswer() throws Exception {
        ModelProperties models = new ModelProperties("deepseek-v4.1-flash", Set.of("kimi-k3"));
        ChatClient chat = AnswerFixtures.client(new StubChatModel(BLANK_TEXT, BLANK_TEXT));
        MockMvc mvc = WebFixture.mvc(WebFixture.chatController(chat, models, memory, locks),
                AnswerServices.of(chat, AnswerFixtures.VALIDATOR, memory, locks), models);

        mvc.perform(get("/answer").param("q", "teste").param("model", "gpt-inexistente"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/chat").param("q", "teste").param("model", "gpt-inexistente"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/answer").param("q", "teste"))
            .andExpect(status().isBadGateway());
    }

    private AnswerService service(ChatModel model) {
        return AnswerServices.of(AnswerFixtures.client(model), AnswerFixtures.VALIDATOR, memory, locks);
    }
}
