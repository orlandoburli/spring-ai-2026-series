package br.com.orlandoburli.procurement.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionTurnAdvisor;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import reactor.core.publisher.Flux;

/** What a conversation stores and reads back, with a stub model and an in-memory log. */
class AnswerServiceSessionTests {

    private static final String VALID = """
        {"text":"A licitação é dispensável nos casos do art. 75.",
         "citations":[{"document":"Lei 14.133/2021","reference":"art. 75"}],
         "confidence":"HIGH"}""";

    private static final String BLANK_TEXT = """
        {"text":" ","citations":[],"confidence":"LOW"}""";

    private static final ValidatorFactory VALIDATION = Validation.buildDefaultValidatorFactory();

    private final SessionService sessions = DefaultSessionService.builder()
        .sessionRepository(InMemorySessionRepository.builder().build())
        .build();
    private final ConversationMemory memory = new ConversationMemory(sessions,
            SessionTurnAdvisor.builder(sessions).build());
    private final SessionLock locks = new SessionLock();

    @AfterAll
    static void close() {
        VALIDATION.close();
    }

    @Test
    void storesOneTurnForARetriedQuestion() {
        StubChatModel model = new StubChatModel(BLANK_TEXT, VALID);

        service(model).answer("Quando é dispensável?", "m", "s1");

        assertThat(sessions.getActiveMessages("s1")).extracting(Message::getText)
            .containsExactly("Quando é dispensável?", "A licitação é dispensável nos casos do art. 75.");
        assertThat(locks.size()).isZero();
    }

    @Test
    void storesNothingWhenNoAnswerIsValid() {
        StubChatModel model = new StubChatModel(BLANK_TEXT, BLANK_TEXT);

        assertThatThrownBy(() -> service(model).answer("pergunta", "m", "s1"))
            .isInstanceOf(InvalidAnswerException.class);

        assertThat(sessions.getActiveMessages("s1")).isEmpty();
        assertThat(locks.size()).isZero();
    }

    @Test
    void sendsTheEarlierTurnsWithTheNextQuestion() {
        StubChatModel model = new StubChatModel(VALID, VALID);
        AnswerService service = service(model);

        service.answer("primeira", "m", "s1");
        service.answer("segunda", "m", "s1");

        assertThat(model.prompts.get(1).getInstructions()).extracting(Message::getText)
            .hasSize(3)
            .startsWith("primeira", "A licitação é dispensável nos casos do art. 75.");
    }

    @Test
    void sendsTheSessionIdBackAndCreatesOneWhenMissing() throws Exception {
        MockMvc mvc = mvc(new StubChatModel(VALID, VALID));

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
        mvc(new StubChatModel()).perform(get("/answer").param("q", "x").header(SessionIds.HEADER, "a b"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void chatStoresTheQuestionAsTypedAndTheStreamedReply() throws Exception {
        MockMvc mvc = mvc(new StubChatModel("Sim."));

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
        ChatClient chat = client(model);
        AnswerService answers = AnswerServices.of(chat, VALIDATION.getValidator(), memory, locks);
        return new ChatController(chat, answers, new ModelProperties("m", Set.of()), memory, locks);
    }

    private AnswerService service(ChatModel model) {
        return AnswerServices.of(client(model), VALIDATION.getValidator(), memory, locks);
    }

    private MockMvc mvc(ChatModel model) {
        return MockMvcBuilders.standaloneSetup(controller(model)).build();
    }

    private static ChatClient client(ChatModel model) {
        Document art75 = Document.builder()
            .text("Lei 14.133/2021\nArt. 75. É dispensável a licitação:")
            .metadata(Map.of("source", "norma", "norma", "lei-14133", "titulo", "Lei 14.133/2021", "artigo", 75))
            .build();
        return ChatClient.builder(model)
            .defaultAdvisors(RetrievalAugmentationAdvisor.builder().documentRetriever(query -> List.of(art75)).build())
            .build();
    }

    /** Streams the first words of an answer and then whatever comes next. */
    private record BrokenStreamModel(Flux<ChatResponse> rest) implements ChatModel {

        @Override
        public ChatResponse call(Prompt prompt) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            return Flux.just(new ChatResponse(List.of(new Generation(new AssistantMessage("Pela")))))
                .concatWith(rest);
        }

        @Override
        public ChatOptions getOptions() {
            return OpenAiChatOptions.builder().model("stub").build();
        }
    }

    private static final class StubChatModel implements ChatModel {

        private final Deque<String> replies;
        private final List<Prompt> prompts = new ArrayList<>();

        StubChatModel(String... replies) {
            this.replies = new ArrayDeque<>(List.of(replies));
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            prompts.add(prompt);
            return new ChatResponse(List.of(new Generation(new AssistantMessage(replies.remove()))));
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            return Flux.defer(() -> Flux.just(call(prompt)));
        }

        @Override
        public ChatOptions getOptions() {
            return OpenAiChatOptions.builder().model("stub").build();
        }
    }
}
