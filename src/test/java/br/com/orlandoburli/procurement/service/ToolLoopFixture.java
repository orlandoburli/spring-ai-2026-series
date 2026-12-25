package br.com.orlandoburli.procurement.service;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.session.SessionService;
import org.springframework.core.Ordered;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import br.com.orlandoburli.procurement.component.answer.AnswerLoop;
import br.com.orlandoburli.procurement.component.answer.DocumentSources;
import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.component.chat.SessionLock;
import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.controller.AskController;
import br.com.orlandoburli.procurement.tool.ToolsFixture;

/** The application around a scripted model: no database, no API key. */
final class ToolLoopFixture {

    final SessionService sessions = AnswerFixtures.sessions();
    final InMemoryPending pending = new InMemoryPending();
    final List<String> scheduled = new ArrayList<>();
    final AtomicInteger searches = new AtomicInteger();
    private final ConversationMemory memory = AnswerFixtures.memory(sessions);

    AnswerService service(ChatModel model, ToolCallingManager manager) {
        return new AnswerService(client(model, manager, true), memory, new SessionLock(), loop(),
                new DocumentSources(), AnswerServices.OPEN);
    }

    MockMvc mvc(ScriptedChatModel model) {
        ToolCallingManager manager = ToolCallingManager.builder().build();
        DecisionService decisions = AnswerServices.decisions(client(model, manager, false), new SessionLock(), pending,
                manager, ToolsFixture.refresh(scheduled), loop());
        return WebFixture.mvc(new AskController(new AskService(service(model, manager), decisions, Meters.open()),
                new ModelProperties("m", Set.of())));
    }

    static ResultActions decide(MockMvc mvc, String decisions) throws Exception {
        return mvc.perform(post("/answer/pending/p0/decisions").contentType(MediaType.APPLICATION_JSON)
            .content("{\"decisions\":" + decisions + "}"));
    }

    static AssistantMessage call(String tool, String arguments) {
        return AssistantMessage.builder()
            .content("")
            .toolCalls(List.of(new AssistantMessage.ToolCall("call-1", "function", tool, arguments)))
            .build();
    }

    private AnswerLoop loop() {
        return AnswerServices.loop(memory, AnswerFixtures.VALIDATOR, pending, ToolsFixture.refresh(scheduled));
    }

    private ChatClient client(ChatModel model, ToolCallingManager manager, boolean searching) {
        var builder = ChatClient.builder(model)
            .defaultTools(new CountingTools())
            .defaultAdvisors(ToolCallingAdvisor.builder().toolCallingManager(manager).build());
        if (searching) {
            builder.defaultAdvisors(RetrievalAugmentationAdvisor.builder()
                .documentRetriever(query -> {
                    searches.incrementAndGet();
                    return List.of(new Document("Contract x"));
                })
                .order(Ordered.HIGHEST_PRECEDENCE + 250)
                .build());
        }
        return builder.build();
    }
}
