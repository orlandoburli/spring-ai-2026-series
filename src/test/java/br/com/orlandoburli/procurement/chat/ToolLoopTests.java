package br.com.orlandoburli.procurement.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionTurnAdvisor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.core.Ordered;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import br.com.orlandoburli.procurement.tools.ToolsFixture;

import tools.jackson.databind.json.JsonMapper;

/** The tool loop and the confirmation flow, with a stub model: no database, no API key. */
class ToolLoopTests {

    private static final String PERIOD = """
        {"period":{"orgaoCnpj":"03533064000146","de":"2026-11-01","ate":"2026-11-30"}}""";

    private static final String COUNTED = """
        {"text":"Foram 30 contratos.","confidence":"HIGH","citations":[
          {"document":"TOOL","reference":"totaisDoOrgao(03533064000146, 2026-11-01, 2026-11-30)"}]}""";

    private static final String SCHEDULED = """
        {"text":"O download foi iniciado.","confidence":"LOW","citations":[]}""";

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    /** Stands for the contract tools, without a database. */
    static class Counts {

        record Period(String orgaoCnpj, String de, String ate) {
        }

        record Totals(int contratos) {
        }

        @Tool(description = "Count contracts")
        Totals totaisDoOrgao(Period period) {
            return new Totals(30);
        }
    }

    /** The table, in memory. */
    private static final class InMemoryPending extends PendingToolCalls {

        private final Map<String, PendingCalls> rows = new HashMap<>();

        InMemoryPending() {
            super(mock(JdbcClient.class), JsonMapper.shared(), Clock.systemUTC());
        }

        @Override
        String save(PendingCalls pending) {
            String id = "p" + rows.size();
            rows.put(id, pending);
            return id;
        }

        @Override
        Optional<PendingCalls> find(String id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        boolean remove(String id) {
            return rows.remove(id) != null;
        }
    }

    private final SessionService sessions = DefaultSessionService.builder()
        .sessionRepository(InMemorySessionRepository.builder().build())
        .build();
    private final ConversationMemory memory = new ConversationMemory(sessions,
            SessionTurnAdvisor.builder(sessions).build());
    private final InMemoryPending pending = new InMemoryPending();
    private final List<String> scheduled = new ArrayList<>();
    private final AtomicInteger searches = new AtomicInteger();

    @Test
    void searchesOnceAndStoresTheToolCallsWithTheTurn() {
        StubChatModel model = new StubChatModel(call("totaisDoOrgao", PERIOD), call("totaisDoOrgao", PERIOD),
                text(COUNTED));

        AnswerOutcome outcome = service(model, ToolCallingManager.builder().build()).answer("Quantos?", "m", "s1");

        assertThat(outcome).isInstanceOf(AnswerOutcome.Answered.class);
        assertThat(model.prompts).hasSize(3);
        assertThat(searches).hasValue(1);
        assertThat(sessions.getActiveMessages("s1")).extracting(Message::getMessageType)
            .containsExactly(MessageType.USER, MessageType.ASSISTANT, MessageType.TOOL, MessageType.ASSISTANT,
                    MessageType.TOOL, MessageType.ASSISTANT);
    }

    @Test
    void rejectsAToolCitationWhenTheToolDidNotRun() {
        StubChatModel model = new StubChatModel(text(COUNTED), text(COUNTED));

        assertThatThrownBy(() -> service(model, ToolCallingManager.builder().build()).answer("Quantos?", "m", "s1"))
            .isInstanceOf(InvalidAnswerException.class)
            .hasMessageContaining("is not in the documents provided");
    }

    @Test
    void stopsAtTheToolCallLimitAndStoresNothing() {
        StubChatModel model = new StubChatModel(call("totaisDoOrgao", PERIOD), call("totaisDoOrgao", PERIOD));
        ToolCallingManager manager = ToolCallingManager.builder().maxTotalToolCalls(1).build();

        assertThatThrownBy(() -> service(model, manager).answer("Quantos?", "m", "s1"))
            .isInstanceOf(ToolLimitException.class);
        assertThat(sessions.getActiveMessages("s1")).isEmpty();
    }

    @Test
    void pausesOnTheRefreshAndRunsItOnlyWhenAllowed() throws Exception {
        StubChatModel model = new StubChatModel(call("atualizarDadosDoOrgao", PERIOD), text(SCHEDULED));
        MockMvc mvc = mvc(model);

        mvc.perform(get("/answer").param("q", "Baixe os contratos"))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.pendente").value("p0"))
            .andExpect(jsonPath("$.chamadas[0].chave").value("call-1"))
            .andExpect(jsonPath("$.chamadas[0].ferramenta").value("atualizarDadosDoOrgao"))
            .andExpect(jsonPath("$.chamadas[0].argumentos.period.de").value("2026-11-01"));
        assertThat(scheduled).isEmpty();

        // A decision for another call, or none, changes nothing.
        decide(mvc, "[]").andExpect(status().isBadRequest());
        decide(mvc, "[{\"chave\":\"other\",\"permitir\":true}]").andExpect(status().isBadRequest());
        assertThat(pending.rows).hasSize(1);

        decide(mvc, "[{\"chave\":\"call-1\",\"permitir\":true}]")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.text").value("O download foi iniciado."));
        assertThat(scheduled).containsExactly("03533064000146 2026-11-01 2026-11-30");
        // The search does not run again, and the resumed request carries the result.
        assertThat(searches).hasValue(1);
        assertThat(results(model.prompts.get(1))).singleElement().asString().contains("job-1");

        decide(mvc, "[{\"chave\":\"call-1\",\"permitir\":true}]").andExpect(status().isNotFound());
    }

    @Test
    void tellsTheModelWhyACallWasDenied() throws Exception {
        StubChatModel model = new StubChatModel(call("atualizarDadosDoOrgao", PERIOD), text(SCHEDULED));
        MockMvc mvc = mvc(model);
        mvc.perform(get("/answer").param("q", "Baixe os contratos")).andExpect(status().isAccepted());

        decide(mvc, "[{\"chave\":\"call-1\",\"permitir\":false,\"mensagem\":\"agora não\"}]")
            .andExpect(status().isOk());

        assertThat(scheduled).isEmpty();
        assertThat(results(model.prompts.get(1))).containsExactly("agora não");
    }

    private static org.springframework.test.web.servlet.ResultActions decide(MockMvc mvc, String decisions)
            throws Exception {
        return mvc.perform(post("/answer/pendentes/p0/decisoes").contentType(MediaType.APPLICATION_JSON)
            .content("{\"decisoes\":" + decisions + "}"));
    }

    private static List<String> results(Prompt prompt) {
        return prompt.getInstructions()
            .stream()
            .filter(ToolResponseMessage.class::isInstance)
            .flatMap(message -> ((ToolResponseMessage) message).getResponses().stream())
            .map(ToolResponseMessage.ToolResponse::responseData)
            .toList();
    }

    private MockMvc mvc(StubChatModel model) {
        ToolCallingManager manager = ToolCallingManager.builder().build();
        AnswerService answers = service(model, manager);
        return MockMvcBuilders
            .standaloneSetup(new ChatController(client(model, manager, true), answers,
                    new ModelProperties("m", Set.of()), memory, new SessionLock()))
            .build();
    }

    private AnswerService service(ChatModel model, ToolCallingManager manager) {
        return new AnswerService(client(model, manager, true), client(model, manager, false), VALIDATOR, memory,
                new SessionLock(), pending, manager, ToolsFixture.contracts(), ToolsFixture.refresh(scheduled));
    }

    private ChatClient client(ChatModel model, ToolCallingManager manager, boolean searching) {
        var builder = ChatClient.builder(model)
            .defaultTools(new Counts())
            .defaultAdvisors(ToolCallingAdvisor.builder().toolCallingManager(manager).build());
        if (searching) {
            builder.defaultAdvisors(RetrievalAugmentationAdvisor.builder()
                .documentRetriever(query -> {
                    searches.incrementAndGet();
                    return List.of(new Document("Contrato x"));
                })
                .order(Ordered.HIGHEST_PRECEDENCE + 250)
                .build());
        }
        return builder.build();
    }

    private static AssistantMessage call(String tool, String arguments) {
        return AssistantMessage.builder()
            .content("")
            .toolCalls(List.of(new AssistantMessage.ToolCall("call-1", "function", tool, arguments)))
            .build();
    }

    private static AssistantMessage text(String text) {
        return new AssistantMessage(text);
    }

    private static final class StubChatModel implements ChatModel {

        private final Deque<AssistantMessage> replies;
        private final List<Prompt> prompts = new ArrayList<>();

        StubChatModel(AssistantMessage... replies) {
            this.replies = new ArrayDeque<>(List.of(replies));
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            prompts.add(prompt);
            return new ChatResponse(List.of(new Generation(replies.remove())));
        }

        @Override
        public ChatOptions getOptions() {
            return OpenAiChatOptions.builder().model("stub").build();
        }
    }
}
