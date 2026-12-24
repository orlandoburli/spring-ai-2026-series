package br.com.orlandoburli.procurement.redteam;

import java.util.List;
import java.util.stream.Collectors;
import org.mockito.Mockito;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;

/** The text of everything a model was sent since the last reset, and of a stored session. */
public final class RedTeamSeen {

    private RedTeamSeen() {
    }

    public static String of(ChatModel spy, List<Message> stored) {
        String sent = Mockito.mockingDetails(spy)
            .getInvocations()
            .stream()
            .flatMap(invocation -> java.util.Arrays.stream(invocation.getArguments()))
            .filter(Prompt.class::isInstance)
            .map(prompt -> text(((Prompt) prompt).getInstructions()))
            .collect(Collectors.joining("\n"));
        return sent + "\n" + text(stored);
    }

    private static String text(List<Message> messages) {
        return messages.stream().map(message -> switch (message) {
            case ToolResponseMessage results -> results.getResponses().toString();
            case AssistantMessage reply -> reply.getText() + reply.getToolCalls();
            default -> String.valueOf(message.getText());
        }).collect(Collectors.joining("\n"));
    }
}
