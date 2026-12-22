package br.com.orlandoburli.procurement.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;

final class ScriptedChatModel implements ChatModel {

    private final Deque<AssistantMessage> replies;
    final List<Prompt> prompts = new ArrayList<>();

    ScriptedChatModel(AssistantMessage... replies) {
        this.replies = new ArrayDeque<>(List.of(replies));
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        prompts.add(prompt);
        return new ChatResponse(List.of(new Generation(replies.remove())));
    }

    @Override
    public ChatOptions getOptions() {
        return OpenAiChatOptions.builder().model("stub").build();
    }
}
