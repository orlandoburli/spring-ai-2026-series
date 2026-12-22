package br.com.orlandoburli.procurement.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;

/** Replies with the given texts, in order, and records the prompts it received. */
final class StubChatModel implements ChatModel {

    private final Deque<String> replies;
    final List<Prompt> prompts = new ArrayList<>();

    StubChatModel(String... replies) {
        this.replies = new ArrayDeque<>(List.of(replies));
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        prompts.add(prompt);
        return new ChatResponse(List.of(new Generation(new AssistantMessage(replies.remove()))));
    }

    @Override
    public ChatOptions getOptions() {
        return OpenAiChatOptions.builder().model("stub").build();
    }

    /** Every message of one call, as one text. */
    String messages(int call) {
        return prompts.get(call).getInstructions().stream()
            .map(Message::getText)
            .collect(Collectors.joining("\n"));
    }

    String userText(int call) {
        return prompts.get(call).getUserMessage().getText();
    }
}
