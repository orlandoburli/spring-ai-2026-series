package br.com.orlandoburli.procurement.dao;

import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;

import br.com.orlandoburli.procurement.model.chat.PendingCalls;
import br.com.orlandoburli.procurement.model.chat.StoredConversation;
import br.com.orlandoburli.procurement.model.chat.StoredMessage;

/** Spring AI's messages, to and from the form that is stored. */
final class StoredMessages {

    private StoredMessages() {
    }

    static StoredConversation conversation(PendingCalls pending) {
        return new StoredConversation(pending.question(), pending.model(),
                pending.prompt().stream().map(StoredMessages::stored).toList(), stored(pending.reply()),
                pending.awaiting(), pending.sources());
    }

    private static StoredMessage stored(Message message) {
        List<AssistantMessage.ToolCall> calls = message instanceof AssistantMessage a ? a.getToolCalls() : List.of();
        List<ToolResponseMessage.ToolResponse> results = message instanceof ToolResponseMessage t
            ? t.getResponses() : List.of();
        return new StoredMessage(message.getMessageType().getValue(), message.getText(), calls, results);
    }

    static Message message(StoredMessage stored) {
        String text = stored.text() == null ? "" : stored.text();
        return switch (stored.role()) {
            case "system" -> new SystemMessage(text);
            case "user" -> new UserMessage(text);
            case "assistant" -> AssistantMessage.builder().content(text).toolCalls(stored.calls()).build();
            case "tool" -> ToolResponseMessage.builder().responses(stored.results()).build();
            default -> throw new IllegalStateException("Unknown role " + stored.role());
        };
    }
}
