package br.com.orlandoburli.procurement.model.chat;

import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.document.Document;

import br.com.orlandoburli.procurement.component.chat.TurnRecorder;

/**
 * What one call to the model did, filled in by {@link TurnRecorder}: the tool calls happen
 * inside the advisor chain, and the response alone does not show them.
 */
public final class TurnLog {

    /** Advisor parameter that carries the log of the call. */
    public static final String KEY = "turnLog";

    /** The messages of the last request to the model: the whole turn so far. */
    private List<Message> prompt = List.of();

    /** What the tool loop returned. */
    private @Nullable ChatResponse reply;

    /** The documents retrieval put in the prompt. */
    private List<Document> documents = List.of();

    public List<Message> prompt() {
        return prompt;
    }

    public void prompt(List<Message> value) {
        prompt = value;
    }

    public @Nullable ChatResponse reply() {
        return reply;
    }

    public void reply(@Nullable ChatResponse value) {
        reply = value;
    }

    public List<Document> documents() {
        return documents;
    }

    public void documents(List<Document> value) {
        documents = value;
    }

    /** The tool calls of this turn and their results, in order. */
    public List<Message> toolExchange() {
        int start = 0;
        for (int i = 0; i < prompt.size(); i++) {
            if (prompt.get(i).getMessageType() == MessageType.USER) {
                start = i + 1;
            }
        }
        return prompt.subList(start, prompt.size())
            .stream()
            .filter(message -> message instanceof ToolResponseMessage
                    || message instanceof AssistantMessage assistant && assistant.hasToolCalls())
            .toList();
    }
}
