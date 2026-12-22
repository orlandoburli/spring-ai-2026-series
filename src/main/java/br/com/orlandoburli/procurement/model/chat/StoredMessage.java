package br.com.orlandoburli.procurement.model.chat;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;

/** A message as JSON: Spring AI's message classes are not made to be read back. */
public record StoredMessage(String role, @Nullable String text, List<AssistantMessage.ToolCall> calls,
        List<ToolResponseMessage.ToolResponse> results) {
}
