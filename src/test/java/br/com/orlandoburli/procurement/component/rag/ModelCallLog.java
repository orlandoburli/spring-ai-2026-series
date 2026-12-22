package br.com.orlandoburli.procurement.component.rag;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

/** The time and tokens of each call to the model. */
final class ModelCallLog {

    private final ConcurrentLinkedQueue<ModelCall> calls = new ConcurrentLinkedQueue<>();

    void clear() {
        calls.clear();
    }

    /** The application's model, noting each call. */
    ChatModel recording(ChatModel model) {
        return new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                long start = System.nanoTime();
                ChatResponse response = model.call(prompt);
                var usage = response.getMetadata().getUsage();
                calls.add(new ModelCall(stage(prompt), Duration.ofNanos(System.nanoTime() - start),
                        usage.getPromptTokens(), usage.getCompletionTokens()));
                return response;
            }

            @Override
            public ChatOptions getOptions() {
                return model.getOptions();
            }
        };
    }

    void print() {
        System.out.println("\nFull pipeline, per model call (median time, mean tokens):");
        calls.stream().map(ModelCall::stage).distinct().sorted().forEach(stage -> {
            List<ModelCall> of = calls.stream().filter(call -> call.stage().equals(stage)).toList();
            System.out.printf("  %-8s %d calls, %s, %.0f in, %.0f out%n", stage, of.size(),
                    Timings.seconds(Timings.median(of.stream().map(ModelCall::time).toList())),
                    of.stream().mapToInt(ModelCall::input).average().orElse(0),
                    of.stream().mapToInt(ModelCall::output).average().orElse(0));
        });
    }

    private static String stage(Prompt prompt) {
        String text = prompt.getContents();
        if (text.contains("Extract search filters")) {
            return "filters";
        }
        if (text.contains("Score how well")) {
            return "rerank";
        }
        return text.contains("Rewrite the question") ? "rewrite" : "expand";
    }
}
