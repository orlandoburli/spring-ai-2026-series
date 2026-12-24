package br.com.orlandoburli.procurement.component.answer;

import java.util.Map;
import br.com.orlandoburli.procurement.component.guard.GuardedTools;
import br.com.orlandoburli.procurement.component.guard.PersonalDataRedactor;
import br.com.orlandoburli.procurement.model.guard.TokenMap;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallDecision;
import org.springframework.ai.model.tool.ToolCallDecisions;
import org.springframework.ai.model.tool.ToolCallLimitExceededException;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.exception.ToolLimitException;
import br.com.orlandoburli.procurement.model.chat.Decision;
import br.com.orlandoburli.procurement.model.chat.PendingCalls;
import br.com.orlandoburli.procurement.tool.ContractTool;
import br.com.orlandoburli.procurement.tool.RefreshTools;

/** Applies the person's decisions to a paused conversation. */
@Component
@Profile("!worker")
public class PausedCallExecutor {

    private final ToolCallingManager toolCalls;
    private final List<ToolCallback> allTools;

    public PausedCallExecutor(ToolCallingManager toolCalls, List<ContractTool> contracts, RefreshTools refresh,
            GuardedTools guarded) {
        this.toolCalls = toolCalls;
        this.allTools = List.of(guarded.wrap(Stream.concat(contracts.stream(), Stream.of(refresh)).toArray()));
    }

    /** The conversation with the results of the paused calls. */
    public List<Message> execute(PendingCalls found, List<Decision> decisions, TokenMap tokens) {
        // A call the person was not asked about, such as a read in the same reply, runs.
        List<ToolCallDecision> all = new ArrayList<>();
        for (String key : ToolCallDecisions.toolCallKeys(found.reply())) {
            all.add(decisions.stream()
                .filter(decision -> decision.key().equals(key))
                .findFirst()
                .map(decision -> decision.allow() ? ToolCallDecision.allow(key) : deny(key, decision.message(), tokens))
                .orElseGet(() -> ToolCallDecision.allow(key)));
        }
        var options = ToolCallingChatOptions.builder()
            .toolCallbacks(allTools)
            .toolContext(Map.of(TokenMap.KEY, tokens))
            .build();
        try {
            return toolCalls
                .executeToolCalls(new Prompt(found.prompt(), options),
                        new ChatResponse(List.of(new Generation(found.reply()))), new ToolCallDecisions(all))
                .conversationHistory();
        }
        catch (ToolCallLimitExceededException e) {
            throw new ToolLimitException();
        }
    }

    /** The reason is free text from the person, and it reaches the model and the session. */
    private static ToolCallDecision deny(String key, @Nullable String message, TokenMap tokens) {
        return message == null || message.isBlank()
                ? ToolCallDecision.deny(key)
                : ToolCallDecision.deny(key, PersonalDataRedactor.tokenize(message, tokens));
    }
}
