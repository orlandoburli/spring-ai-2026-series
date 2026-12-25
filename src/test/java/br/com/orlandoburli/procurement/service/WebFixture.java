package br.com.orlandoburli.procurement.service;

import static org.mockito.Mockito.mock;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.component.chat.SessionLock;
import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.controller.AskController;
import br.com.orlandoburli.procurement.controller.ApiExceptionHandler;
import br.com.orlandoburli.procurement.controller.ChatController;

/** Both controllers and the error handler, without the application context. */
final class WebFixture {

    private WebFixture() {
    }

    static ChatController chatController(ChatClient chat, ModelProperties models, ConversationMemory memory,
            SessionLock locks) {
        return new ChatController(new ChatStreamService(chat, memory, locks, AnswerServices.OPEN, AnswerServices.OUTPUT), models,
                Meters.open());
    }

    static MockMvc mvc(ChatController chat, AnswerService answers, ModelProperties models) {
        return mvc(chat, new AskController(new AskService(answers, mock(DecisionService.class), Meters.open()), models));
    }

    static MockMvc mvc(Object... controllers) {
        return MockMvcBuilders.standaloneSetup(controllers).setControllerAdvice(new ApiExceptionHandler())
            .setApiVersionStrategy(ApiVersions.strategy())
            .build();
    }
}
