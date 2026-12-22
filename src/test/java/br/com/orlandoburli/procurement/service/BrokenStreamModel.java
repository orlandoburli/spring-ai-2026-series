package br.com.orlandoburli.procurement.service;

import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;

import reactor.core.publisher.Flux;

/** Streams the first words of an answer and then whatever comes next. */
record BrokenStreamModel(Flux<ChatResponse> rest) implements ChatModel {

    @Override
    public ChatResponse call(Prompt prompt) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return Flux.just(new ChatResponse(List.of(new Generation(new AssistantMessage("Pela")))))
            .concatWith(rest);
    }

    @Override
    public ChatOptions getOptions() {
        return OpenAiChatOptions.builder().model("stub").build();
    }
}
