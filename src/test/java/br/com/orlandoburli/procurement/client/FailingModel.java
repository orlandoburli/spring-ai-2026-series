package br.com.orlandoburli.procurement.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;

/** Replies or fails in the order given. */
class FailingModel implements ChatModel {

    final AtomicInteger calls = new AtomicInteger();
    private final Deque<Object> script;

    FailingModel(Object... script) {
        this.script = new ArrayDeque<>(List.of(script));
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        calls.incrementAndGet();
        Object next = script.remove();
        if (next instanceof RuntimeException failure) {
            throw failure;
        }
        return new ChatResponse(List.of(new Generation((AssistantMessage) next)));
    }

    @Override
    public ChatOptions getOptions() {
        return OpenAiChatOptions.builder().model("stub").build();
    }
}
