package br.com.orlandoburli.procurement.model.chat;

import java.util.List;
import java.util.Set;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;

import br.com.orlandoburli.procurement.model.chat.RetrievedSources;

/**
 * A conversation paused on a tool call that needs a decision.
 *
 * @param prompt the messages the model answered
 * @param reply its reply, with the tool calls, none of which ran
 * @param awaiting the keys of the calls a person has to decide
 * @param sources what retrieval found for the question
 */
public record PendingCalls(String sessionId, String question, String model, List<Message> prompt, AssistantMessage reply,
        Set<String> awaiting, RetrievedSources sources) {
}
