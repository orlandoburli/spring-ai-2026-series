package br.com.orlandoburli.procurement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.SessionService;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

import reactor.core.publisher.Flux;

import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.component.chat.SessionIds;
import br.com.orlandoburli.procurement.component.chat.SessionLock;
import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.controller.ChatController;

/** A streamed turn is stored only when the stream completes. */
class ChatStreamTests {

    private final SessionService sessions = AnswerFixtures.sessions();
    private final ConversationMemory memory = AnswerFixtures.memory(sessions);
    private final SessionLock locks = new SessionLock();

    @Test
    void chatStoresTheQuestionAsTypedAndTheStreamedReply() throws Exception {
        MockMvc mvc = WebFixture.mvc(controller(new RecordingChatModel("Sim.")));

        var started = mvc.perform(get("/chat").param("q", "Posso dispensar?").header(SessionIds.HEADER, "s2"))
            .andExpect(request().asyncStarted())
            .andReturn();
        started.getAsyncResult(5_000);
        mvc.perform(asyncDispatch(started)).andExpect(status().isOk());

        // Without the retrieved documents that the RAG advisor adds to the prompt.
        assertThat(sessions.getActiveMessages("s2")).extracting(Message::getText)
            .containsExactly("Posso dispensar?", "Sim.");
        assertThat(locks.size()).isZero();
    }

    @Test
    void chatStoresNothingWhenTheStreamFails() {
        ChatController controller = controller(new BrokenStreamModel(Flux.error(new IllegalStateException("cut"))));

        assertThatThrownBy(() -> chat(controller, "s3").blockLast()).hasRootCauseMessage("cut");

        assertThat(sessions.getActiveMessages("s3")).isEmpty();
        assertThat(locks.size()).isZero();
    }

    @Test
    void chatStoresNothingWhenTheClientStopsReading() {
        ChatController controller = controller(new BrokenStreamModel(Flux.never()));

        assertThat(chat(controller, "s4").blockFirst()).isEqualTo("Pela");

        assertThat(sessions.getActiveMessages("s4")).isEmpty();
        assertThat(locks.size()).isZero();
    }

    private static Flux<String> chat(ChatController controller, String session) {
        return controller.chat("pergunta", null, session, new MockHttpServletResponse());
    }

    private ChatController controller(ChatModel model) {
        return WebFixture.chatController(AnswerFixtures.client(model), new ModelProperties("m", Set.of()), memory,
                locks);
    }
}
