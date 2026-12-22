package br.com.orlandoburli.procurement.component.answer;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.chat.client.advisor.StructuredOutputValidationAdvisor;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.model.chat.Answer;

/** One call to the model for a structured answer, with its advisors. */
@Component
@Profile("!worker")
public class ModelCaller {

    private final ChatClient chat;
    private final ConversationMemory memory;

    // Added per request, not as a default advisor: it does not support streaming, and
    // /chat uses the same ChatClient. Spring AI's default is three retries.
    private final StructuredOutputValidationAdvisor schemaValidation = StructuredOutputValidationAdvisor.builder()
        .outputType(Answer.class)
        .maxRepeatAttempts(1)
        .build();

    public ModelCaller(ChatClient chat, ConversationMemory memory) {
        this.chat = chat;
        this.memory = memory;
    }

    ResponseEntity<ChatResponse, Answer> ask(String question, List<Message> history, @Nullable String feedback,
            String model, String sessionId) {
        var request = chat.prompt().messages(history);
        if (feedback != null) {
            // Sent apart from the question, so the search runs on the question alone.
            request.messages(new SystemMessage(feedback));
        }
        return request
            .user(question)
            .options(ChatOptions.builder().model(model))
            .advisors(schemaValidation, memory.turns())
            .advisors(SessionAdvisors.session(sessionId))
            .call()
            .responseEntity(Answer.class, spec -> spec.useProviderStructuredOutput());
    }
}
