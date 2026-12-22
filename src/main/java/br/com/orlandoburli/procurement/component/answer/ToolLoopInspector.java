package br.com.orlandoburli.procurement.component.answer;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.model.tool.ToolCallDecisions;
import org.springframework.ai.model.tool.ToolCallLimitExceededException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.chat.TurnLog;

/** How the tool loop of a call ended, and what it did, for the log. */
@Component
@Profile("!worker")
public class ToolLoopInspector {

    private static final Log log = LogFactory.getLog(ToolLoopInspector.class);

    boolean stopped(@Nullable ChatResponse response) {
        return response != null
                && (limitReached(response) || !ToolCallDecisions.awaitingDecision(response).isEmpty());
    }

    boolean limitReached(@Nullable ChatResponse response) {
        return response != null && response.getResults()
            .stream()
            .anyMatch(result -> ToolCallLimitExceededException.FINISH_REASON
                .equals(result.getMetadata().getFinishReason()));
    }

    /** What the model asked the tools for, to follow the loop in the log. */
    void logToolCalls(TurnLog seen) {
        seen.toolExchange()
            .stream()
            .filter(AssistantMessage.class::isInstance)
            .flatMap(message -> ((AssistantMessage) message).getToolCalls().stream())
            .forEach(call -> log.info("tool " + call.name() + " " + call.arguments()));
    }

    void logUsage(@Nullable ChatResponse response) {
        if (response != null && log.isDebugEnabled()) {
            var usage = response.getMetadata().getUsage();
            log.debug("tokens: prompt " + usage.getPromptTokens() + ", completion " + usage.getCompletionTokens());
        }
    }
}
