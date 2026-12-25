package br.com.orlandoburli.procurement.component.cost;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Component;

import com.openai.core.JsonValue;
import com.openai.models.completions.CompletionUsage;
import com.openai.models.embeddings.CreateEmbeddingResponse;

import br.com.orlandoburli.procurement.model.cost.CostReading;

/**
 * Spring AI's Usage has tokens only. The OpenAI SDK keeps the fields it does not know,
 * so OpenCode's cost is read from the native usage object.
 */
@Component
public class UsageReader {

    public Optional<CostReading> read(@Nullable Usage usage) {
        Map<String, JsonValue> extra = extra(usage == null ? null : usage.getNativeUsage());
        BigDecimal cost = number(extra.get("cost"));
        if (cost == null) {
            return Optional.empty();
        }
        Map<String, JsonValue> opencode = object(extra.get("opencode"));
        BigDecimal list = number(opencode.get("list_cost"));
        return Optional.of(new CostReading(cost, list == null ? cost : list, text(opencode.get("billing_source"))));
    }

    private static Map<String, JsonValue> extra(@Nullable Object nativeUsage) {
        if (nativeUsage instanceof CompletionUsage chat) {
            return chat._additionalProperties();
        }
        if (nativeUsage instanceof CreateEmbeddingResponse.Usage embedding) {
            return embedding._additionalProperties();
        }
        return Map.of();
    }

    // The SDK's accessors are Kotlin generics that erase to Object for Java callers.
    private static @Nullable BigDecimal number(@Nullable JsonValue value) {
        if (value == null) {
            return null;
        }
        Object number = value.asNumber().orElse(null);
        return number == null ? null : new BigDecimal(number.toString());
    }

    private static String text(@Nullable JsonValue value) {
        Object text = value == null ? null : value.asString().orElse(null);
        return text == null ? "unknown" : text.toString();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, JsonValue> object(@Nullable JsonValue value) {
        Object object = value == null ? null : value.asObject().orElse(null);
        return object == null ? Map.of() : (Map<String, JsonValue>) object;
    }
}
