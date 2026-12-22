package br.com.orlandoburli.procurement.component.answer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import br.com.orlandoburli.procurement.model.chat.RetrievedSources;
import br.com.orlandoburli.procurement.model.chat.ToolCallRef;

/** Adds to the sources what the tool calls of the turn returned. */
@Component
public class ToolSources {

    private static final JsonMapper JSON = JsonMapper.shared();

    public RetrievedSources add(RetrievedSources sources, List<Message> toolExchange) {
        Set<String> numbers = new HashSet<>(sources.contracts());
        Set<ToolCallRef> calls = new HashSet<>(sources.toolCalls());
        Map<String, AssistantMessage.ToolCall> asked = new HashMap<>();
        for (Message message : toolExchange) {
            if (message instanceof AssistantMessage assistant) {
                assistant.getToolCalls().forEach(call -> asked.put(call.id(), call));
            }
            else if (message instanceof ToolResponseMessage results) {
                for (ToolResponseMessage.ToolResponse result : results.getResponses()) {
                    AssistantMessage.ToolCall call = asked.get(result.id());
                    // A refused or denied call has a message for a result, not data.
                    if (call == null || !returnedData(result.responseData())) {
                        continue;
                    }
                    calls.add(reference(call));
                    Matcher number = CitationPatterns.CONTROL_NUMBER.matcher(result.responseData());
                    while (number.find()) {
                        numbers.add(number.group());
                    }
                }
            }
        }
        return new RetrievedSources(numbers, sources.norms(), calls);
    }

    private static ToolCallRef reference(AssistantMessage.ToolCall call) {
        List<String> values = new ArrayList<>();
        values(JSON.readValue(call.arguments(), Object.class), values);
        return new ToolCallRef(call.name(), values);
    }

    private static boolean returnedData(String result) {
        return result.startsWith("{") && !result.startsWith("{\"error\"") || result.startsWith("[");
    }

    private static void values(@Nullable Object json, List<String> into) {
        if (json instanceof Map<?, ?> object) {
            object.values().forEach(value -> values(value, into));
        }
        else if (json instanceof List<?> array) {
            array.forEach(value -> values(value, into));
        }
        else if (json != null && !(json instanceof Number)) {
            // A limit on the number of rows does not say which data this is, and is often left out.
            into.add(json.toString());
        }
    }
}
