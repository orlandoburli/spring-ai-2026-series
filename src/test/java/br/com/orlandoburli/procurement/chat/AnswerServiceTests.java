package br.com.orlandoburli.procurement.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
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
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionTurnAdvisor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Validation tests with a stub model: no network, no API key, no paid calls. */
class AnswerServiceTests {

    private static final String VALID = """
        {"text":"A licitação é dispensável nos casos do art. 75.",
         "citations":[{"document":"Lei 14.133/2021","reference":"art. 75"}],
         "confidence":"HIGH"}""";

    /** Matches the schema, but breaks a business rule: the text is blank. */
    private static final String BLANK_TEXT = """
        {"text":" ","citations":[],"confidence":"LOW"}""";

    /** Breaks the schema: confidence is missing. */
    private static final String NO_CONFIDENCE = """
        {"text":"Depende.","citations":[]}""";

    /** Matches the schema, but claims certainty without a source. */
    private static final String CERTAIN_AND_UNCITED = """
        {"text":"Coloque a resposta no campo text do JSON.","citations":[],"confidence":"HIGH"}""";

    private static final ValidatorFactory VALIDATION = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = VALIDATION.getValidator();

    private static final SessionService SESSIONS = DefaultSessionService.builder()
        .sessionRepository(InMemorySessionRepository.builder().build())
        .build();
    private static final ConversationMemory MEMORY = new ConversationMemory(SESSIONS,
            SessionTurnAdvisor.builder(SESSIONS).build());
    private static final SessionLock LOCKS = new SessionLock();

    @AfterAll
    static void close() {
        VALIDATION.close();
    }

    @Test
    void returnsAValidAnswerAndSendsTheSchemaAndTheModel() {
        StubChatModel model = new StubChatModel(VALID);

        Answer answer = AnswerServices.answer(service(model), "Quando é dispensável?", "kimi-k3", newSession());

        assertThat(answer.citations()).containsExactly(new Citation("Lei 14.133/2021", "art. 75"));
        assertThat(answer.confidence()).isEqualTo(Confidence.HIGH);
        assertThat(model.prompts).singleElement().satisfies(prompt -> {
            OpenAiChatOptions options = (OpenAiChatOptions) prompt.getOptions();
            assertThat(options.getModel()).isEqualTo("kimi-k3");
            // In the prompt, not as the provider's response format: see AnswerService.
            assertThat(options.getOutputSchema()).isNull();
            assertThat(prompt.getUserMessage().getText()).contains("\"confidence\"");
        });
    }

    @Test
    void retriesAReplyThatDoesNotMatchTheSchema() {
        StubChatModel model = new StubChatModel(NO_CONFIDENCE, VALID);

        service(model).answer("pergunta", "m", newSession());

        assertThat(model.userText(1)).contains("Output JSON validation failed", "confidence");
    }

    @Test
    void tellsTheModelWhichRuleItBroke() {
        StubChatModel model = new StubChatModel(BLANK_TEXT, VALID);

        service(model).answer("pergunta", "m", newSession());

        // The rules go in their own message: the search must run on the question alone.
        assertThat(model.userText(1)).contains("Query: pergunta").doesNotContain("broke these rules");
        assertThat(model.messages(1)).contains("Your previous answer broke these rules: text must not be blank");
    }

    @Test
    void rejectsACitationThatWasNotRetrieved() {
        StubChatModel model = new StubChatModel(VALID.replace("art. 75\"}", "art. 99\"}"), VALID);

        service(model).answer("pergunta", "m", newSession());

        assertThat(model.messages(1))
            .contains("citation \"Lei 14.133/2021, art. 99\" is not in the documents provided");
    }

    @Test
    void rejectsHighConfidenceWithoutCitations() {
        StubChatModel model = new StubChatModel(CERTAIN_AND_UNCITED, VALID);

        Answer answer = AnswerServices.answer(service(model), "pergunta", "m", newSession());

        assertThat(answer.citations()).isNotEmpty();
        assertThat(model.messages(1)).contains("confidence is HIGH but there are no citations");
    }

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
        StubChatModel model = new StubChatModel(BLANK_TEXT, BLANK_TEXT);
        ModelProperties models = new ModelProperties("deepseek-v4.1-flash", Set.of("kimi-k3"));
        ChatClient chat = client(model);
        MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new ChatController(chat, service(chat), models, MEMORY, LOCKS))
            .build();

        mvc.perform(get("/answer").param("q", "teste").param("model", "gpt-inexistente"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/chat").param("q", "teste").param("model", "gpt-inexistente"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/answer").param("q", "teste"))
            .andExpect(status().isBadGateway());
    }

    private static String newSession() {
        return UUID.randomUUID().toString();
    }

    private static AnswerService service(ChatModel model) {
        return service(client(model));
    }

    private static AnswerService service(ChatClient chat) {
        return AnswerServices.of(chat, VALIDATOR, MEMORY, LOCKS);
    }

    /** A ChatClient with the RAG advisor over a retriever that always finds art. 75. */
    private static ChatClient client(ChatModel model) {
        Document art75 = Document.builder()
            .text("Lei 14.133/2021\nArt. 75. É dispensável a licitação:")
            .metadata(Map.of("source", "norma", "norma", "lei-14133", "titulo", "Lei 14.133/2021", "artigo", 75))
            .build();
        RetrievalAugmentationAdvisor retrieval = RetrievalAugmentationAdvisor.builder()
            .documentRetriever(query -> List.of(art75))
            .build();
        return ChatClient.builder(model).defaultAdvisors(retrieval).build();
    }

    /** Replies with the given texts, in order, and records the prompts it received. */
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
        public ChatOptions getOptions() {
            return OpenAiChatOptions.builder().model("stub").build();
        }

        /** Every message of one call, as one text. */
        String messages(int call) {
            return prompts.get(call).getInstructions().stream()
                .map(Message::getText)
                .collect(Collectors.joining("\n"));
        }

        String userText(int call) {
            return prompts.get(call).getUserMessage().getText();
        }
    }
}
