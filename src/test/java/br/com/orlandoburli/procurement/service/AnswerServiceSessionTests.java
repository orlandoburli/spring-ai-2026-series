package br.com.orlandoburli.procurement.service;

import static br.com.orlandoburli.procurement.service.AnswerFixtures.BLANK_TEXT;
import static br.com.orlandoburli.procurement.service.AnswerFixtures.VALID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.SessionService;
import org.springframework.test.web.servlet.MockMvc;

import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.component.chat.SessionIds;
import br.com.orlandoburli.procurement.component.chat.SessionLock;
import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.exception.InvalidAnswerException;

/** What a conversation stores and reads back, with a stub model and an in-memory log. */
class AnswerServiceSessionTests {

    private final SessionService sessions = AnswerFixtures.sessions();
    private final ConversationMemory memory = AnswerFixtures.memory(sessions);
    private final SessionLock locks = new SessionLock();

    @Test
    void storesOneTurnForARetriedQuestion() {
        RecordingChatModel model = new RecordingChatModel(BLANK_TEXT, VALID);

        service(model).answer("Quando é dispensável?", "m", "s1");

        assertThat(sessions.getActiveMessages("s1")).extracting(Message::getText)
            .containsExactly("Quando é dispensável?", "A licitação é dispensável nos casos do art. 75.");
        assertThat(locks.size()).isZero();
    }

    @Test
    void storesNothingWhenNoAnswerIsValid() {
        RecordingChatModel model = new RecordingChatModel(BLANK_TEXT, BLANK_TEXT);

        assertThatThrownBy(() -> service(model).answer("pergunta", "m", "s1"))
            .isInstanceOf(InvalidAnswerException.class);

        assertThat(sessions.getActiveMessages("s1")).isEmpty();
        assertThat(locks.size()).isZero();
    }

    @Test
    void sendsTheEarlierTurnsWithTheNextQuestion() {
        RecordingChatModel model = new RecordingChatModel(VALID, VALID);
        AnswerService service = service(model);

        service.answer("primeira", "m", "s1");
        service.answer("segunda", "m", "s1");

        assertThat(model.prompts.get(1).getInstructions()).extracting(Message::getText)
            .hasSize(3)
            .startsWith("primeira", "A licitação é dispensável nos casos do art. 75.");
    }

    @Test
    void sendsTheSessionIdBackAndCreatesOneWhenMissing() throws Exception {
        MockMvc mvc = mvc(new RecordingChatModel(VALID, VALID));

        String created = mvc.perform(get("/answer").param("q", "primeira"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getHeader(SessionIds.HEADER);

        assertThat(created).isNotBlank();
        String returned = mvc.perform(get("/answer").param("q", "segunda").header(SessionIds.HEADER, created))
            .andReturn().getResponse().getHeader(SessionIds.HEADER);
        assertThat(returned).isEqualTo(created);
        assertThat(sessions.getActiveMessages(created)).hasSize(4);
    }

    @Test
    void rejectsASessionIdThatIsNotAnId() throws Exception {
        mvc(new RecordingChatModel()).perform(get("/answer").param("q", "x").header(SessionIds.HEADER, "a b"))
            .andExpect(status().isBadRequest());
    }

    private AnswerService service(ChatModel model) {
        return AnswerServices.of(AnswerFixtures.client(model), AnswerFixtures.VALIDATOR, memory, locks);
    }

    private MockMvc mvc(ChatModel model) {
        ModelProperties models = new ModelProperties("m", Set.of());
        ChatClient chat = AnswerFixtures.client(model);
        return WebFixture.mvc(WebFixture.chatController(chat, models, memory, locks),
                AnswerServices.of(chat, AnswerFixtures.VALIDATOR, memory, locks), models);
    }
}
