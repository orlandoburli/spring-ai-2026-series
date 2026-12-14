package br.com.orlandoburli.procurement.chat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.document.Document;

import tools.jackson.databind.json.JsonMapper;

/**
 * What the model was given, and therefore what it may cite: the retrieved documents and
 * the tool calls of the turn.
 *
 * @param contracts control numbers, retrieved or returned by a tool
 * @param norms the articles retrieved of each norm, by the norm's number, such as 14.133/2021
 * @param toolCalls the calls that ran and returned data
 */
record RetrievedSources(Set<String> contracts, Map<String, Set<String>> norms, Set<ToolCallRef> toolCalls) {

    /** A tool call by its name and the identifiers and dates it was given. */
    record ToolCallRef(String name, List<String> arguments) {
    }

    /** The document name of a citation of a tool result. */
    static final String TOOL = "TOOL";

    private static final Pattern CONTROL_NUMBER = Pattern.compile("[0-9A-Z]{14}-\\d-\\d{6}/\\d{4}");

    private static final JsonMapper JSON = JsonMapper.shared();

    // A heading inside an article document. Article 178 carries several (337-E to 337-P).
    private static final Pattern HEADING = Pattern.compile("(?m)^\\s*Art\\.\\s*(\\d+(?:-[A-Z])?)");

    // "art. 75", "Art. 75, III", "artigo 44-A", "article 6º"
    private static final Pattern REFERENCE = Pattern.compile("(?i)\\bart(?:\\.|igo|icle)?\\s*(\\d+(?:-[A-Z])?)");

    // The part of a norm's title that names it, however the model writes the rest.
    private static final Pattern NORM_NUMBER = Pattern.compile("[\\d.]+/\\d{4}");

    static RetrievedSources of(List<Document> documents) {
        Set<String> contracts = new HashSet<>();
        Map<String, Set<String>> norms = new HashMap<>();
        for (Document document : documents) {
            var metadata = document.getMetadata();
            if (metadata.get("numeroControlePNCP") instanceof String number) {
                contracts.add(number);
                continue;
            }
            if (!(metadata.get("titulo") instanceof String title) || document.getText() == null) {
                continue;
            }
            Matcher number = NORM_NUMBER.matcher(title);
            if (!number.find()) {
                continue;
            }
            Set<String> articles = norms.computeIfAbsent(number.group(), key -> new HashSet<>());
            Matcher m = HEADING.matcher(document.getText());
            while (m.find()) {
                articles.add(m.group(1).toUpperCase());
            }
            // A row of the values decree stands for the article of the law it updates.
            if (metadata.get("artigoAlvo") instanceof Number target) {
                String suffix = metadata.get("sufixoAlvo") instanceof String s ? "-" + s : "";
                articles.add(target.intValue() + suffix);
            }
        }
        return new RetrievedSources(contracts, norms, Set.of());
    }

    /** These sources plus what the tool calls of the turn returned. */
    RetrievedSources with(List<Message> toolExchange) {
        Set<String> numbers = new HashSet<>(contracts);
        Set<ToolCallRef> calls = new HashSet<>(toolCalls);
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
                    List<String> values = new ArrayList<>();
                    values(JSON.readValue(call.arguments(), Object.class), values);
                    calls.add(new ToolCallRef(call.name(), values));
                    Matcher number = CONTROL_NUMBER.matcher(result.responseData());
                    while (number.find()) {
                        numbers.add(number.group());
                    }
                }
            }
        }
        return new RetrievedSources(numbers, norms, calls);
    }

    private static boolean returnedData(String result) {
        return result.startsWith("{") && !result.startsWith("{\"erro\"") || result.startsWith("[");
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

    boolean contains(Citation citation) {
        String cited = citation.document() + " " + citation.reference();
        if (citation.document().strip().equalsIgnoreCase(TOOL)) {
            // However the model writes it, the name, identifiers and dates have to be there.
            return toolCalls.stream()
                .anyMatch(call -> citation.reference().contains(call.name())
                        && call.arguments().stream().allMatch(citation.reference()::contains));
        }
        if (contracts.stream().anyMatch(cited::contains)) {
            return true;
        }
        Matcher number = NORM_NUMBER.matcher(citation.document());
        Set<String> articles = number.find() ? norms.get(number.group()) : null;
        if (articles == null) {
            return false;
        }
        Matcher m = REFERENCE.matcher(citation.reference());
        boolean found = false;
        while (m.find()) {
            if (!articles.contains(m.group(1).toUpperCase())) {
                return false;
            }
            found = true;
        }
        return found;
    }
}
