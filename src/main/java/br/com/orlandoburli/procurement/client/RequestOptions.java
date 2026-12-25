package br.com.orlandoburli.procurement.client;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.openai.OpenAiChatOptions;

/** The same request with a stage's settings, another model or usage on the stream. */
final class RequestOptions {

    private RequestOptions() {
    }

    static ChatClientRequest of(ChatClientRequest request, StageOptions stage) {
        if (!(request.prompt().getOptions() instanceof OpenAiChatOptions options)) {
            return request;
        }
        var changed = options.mutate().timeout(stage.timeout());
        if (!stage.reasoningEffort().isBlank()) {
            changed.reasoningEffort(stage.reasoningEffort());
        }
        return with(request, changed.build());
    }

    /** Without it a streamed answer reports no usage, so no cost. */
    static ChatClientRequest streaming(ChatClientRequest request) {
        return request.prompt().getOptions() instanceof OpenAiChatOptions options
                ? with(request, options.mutate().streamUsage(true).build())
                : request;
    }

    static ChatClientRequest withModel(ChatClientRequest request, String model) {
        var options = request.prompt().getOptions();
        return options == null ? request : with(request, options.mutate().model(model).build());
    }

    private static ChatClientRequest with(ChatClientRequest request, ChatOptions options) {
        return request.mutate().prompt(request.prompt().mutate().chatOptions(options).build()).build();
    }
}
