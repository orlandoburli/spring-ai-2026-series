package br.com.orlandoburli.procurement.component.guard;

import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;

import br.com.orlandoburli.procurement.model.guard.TokenMap;

/** The tool calls and results of a turn, as the session may keep them. */
public final class SessionRedaction {

    private SessionRedaction() {
    }

    public static List<Message> redact(List<Message> exchange, TokenMap tokens) {
        return exchange.stream().map(message -> redact(message, tokens)).toList();
    }

    private static Message redact(Message message, TokenMap tokens) {
        if (message instanceof AssistantMessage assistant) {
            return AssistantMessage.builder()
                .content(PersonalDataRedactor.forStorage(String.valueOf(assistant.getText()), tokens))
                .toolCalls(assistant.getToolCalls()
                    .stream()
                    .map(call -> new AssistantMessage.ToolCall(call.id(), call.type(), call.name(),
                            PersonalDataRedactor.forStorage(call.arguments(), tokens)))
                    .toList())
                .build();
        }
        if (message instanceof ToolResponseMessage results) {
            return ToolResponseMessage.builder()
                .responses(results.getResponses()
                    .stream()
                    .map(result -> new ToolResponseMessage.ToolResponse(result.id(), result.name(),
                            PersonalDataRedactor.forStorage(result.responseData(), tokens)))
                    .toList())
                .build();
        }
        return message;
    }
}
