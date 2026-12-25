package br.com.orlandoburli.procurement.component.answer;

import java.util.function.Supplier;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.model.tool.ToolCallDecisions;
import org.springframework.ai.model.tool.ToolCallLimitExceededException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;

import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.TurnLog;

/** How the tool loop of a call ended, and what it did, for the log. */
@Component
@Profile("!worker")
public class ToolLoopInspector {

    private static final Log log = LogFactory.getLog(ToolLoopInspector.class);

    /** Null when the reply is empty, or is not an answer because the tool loop stopped. */
    @Nullable Answer answerOf(Supplier<ResponseEntity<ChatResponse, Answer>> call, TurnLog seen) {
        try {
            ResponseEntity<ChatResponse, Answer> reply = call.get();
            logUsage(reply.response());
            return reply.entity();
        }
        catch (RuntimeException e) {
            // A paused or stopped loop has no answer to parse.
            if (!(e instanceof JacksonException) && !stopped(seen.reply())) {
                throw e;
            }
            return null;
        }
    }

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

    private void logUsage(@Nullable ChatResponse response) {
        if (response != null && log.isDebugEnabled()) {
            var usage = response.getMetadata().getUsage();
            log.debug("tokens: prompt " + usage.getPromptTokens() + ", completion " + usage.getCompletionTokens());
        }
    }
}
