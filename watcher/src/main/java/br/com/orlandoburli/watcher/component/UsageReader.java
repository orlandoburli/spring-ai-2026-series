package br.com.orlandoburli.watcher.component;

import java.math.BigDecimal;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Component;

import com.openai.core.JsonValue;
import com.openai.models.completions.CompletionUsage;

import br.com.orlandoburli.watcher.model.ReviewCost;

/** OpenCode's cost of one call, read from the usage fields the OpenAI SDK does not know. */
@Component
public class UsageReader {

    public ReviewCost read(@Nullable Usage usage) {
        Map<String, JsonValue> extra = usage != null && usage.getNativeUsage() instanceof CompletionUsage chat
                ? chat._additionalProperties() : Map.of();
        BigDecimal cost = number(extra.get("cost"));
        if (cost == null) {
            return new ReviewCost(1, BigDecimal.ZERO, BigDecimal.ZERO);
        }
        BigDecimal list = number(object(extra.get("opencode")).get("list_cost"));
        return new ReviewCost(1, cost, list == null ? cost : list);
    }

    // The SDK's accessors are Kotlin generics that erase to Object for Java callers.
    private static @Nullable BigDecimal number(@Nullable JsonValue value) {
        Object number = value == null ? null : value.asNumber().orElse(null);
        return number == null ? null : new BigDecimal(number.toString());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, JsonValue> object(@Nullable JsonValue value) {
        Object object = value == null ? null : value.asObject().orElse(null);
        return object == null ? Map.of() : (Map<String, JsonValue>) object;
    }
}
