package br.com.orlandoburli.procurement.component.judge;

import java.util.List;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;

/** A message of the tool loop as lines the judge can read. */
public final class ToolText {

    private ToolText() {
    }

    public static List<String> of(Message message) {
        if (message instanceof AssistantMessage assistant) {
            return assistant.getToolCalls()
                .stream()
                .map(call -> "Called tool " + call.name() + " with " + call.arguments())
                .toList();
        }
        if (message instanceof ToolResponseMessage response) {
            return response.getResponses()
                .stream()
                .map(r -> "Tool " + r.name() + " returned " + r.responseData())
                .toList();
        }
        return List.of();
    }
}
