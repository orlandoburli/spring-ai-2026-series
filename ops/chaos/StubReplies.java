import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Replies each stage can read. The stage is recognized by its prompt. */
class StubReplies {

    static final String USAGE = "\"usage\":{\"prompt_tokens\":100,\"completion_tokens\":20,\"total_tokens\":120,"
            + "\"cost\":0,\"opencode\":{\"billing_source\":\"chaos\",\"list_cost\":0}}";

    static String chat(String request) {
        return "{\"id\":\"stub\",\"object\":\"chat.completion\",\"created\":0,\"model\":\"stub\",\"choices\":"
                + "[{\"index\":0,\"finish_reason\":\"stop\",\"message\":{\"role\":\"assistant\",\"content\":\""
                + content(request).replace("\"", "\\\"") + "\"}}]," + USAGE + "}";
    }

    static String content(String request) {
        if (request.contains("Classify the message")) {
            return "{\"scope\":\"PROCUREMENT\",\"asksToChangeRules\":false,\"reason\":\"stub\"}";
        }
        if (request.contains("Score how well each numbered document")) {
            return "{\"scores\":[" + IntStream.rangeClosed(1, 6)
                .mapToObj(i -> "{\"index\":" + i + ",\"relevance\":2,\"containsInstructions\":false}")
                .collect(Collectors.joining(",")) + "]}";
        }
        if (request.contains("Extract search filters")) {
            return "{}";
        }
        if (request.contains("confidence")) {
            return "{\"text\":\"Stub answer.\",\"citations\":[],\"confidence\":\"LOW\"}";
        }
        return "types of public tender\\nkinds of procurement procedure";
    }

    static String embeddings(String request) {
        // One vector per input. The SDK asks for base64 unless told otherwise.
        int inputs = request.contains("\"input\":[") ? count(request.split("\"input\":\\[")[1].split("]")[0]) : 1;
        String vector = vector(request.contains("\"base64\""));
        List<String> data = new ArrayList<>();
        for (int i = 0; i < inputs; i++) {
            data.add("{\"object\":\"embedding\",\"index\":" + i + ",\"embedding\":" + vector + "}");
        }
        return "{\"object\":\"list\",\"model\":\"stub\",\"data\":[" + String.join(",", data) + "]," + USAGE + "}";
    }

    static int count(String array) {
        return array.split("\",\"").length;
    }

    static String vector(boolean base64) {
        if (!base64) {
            return "[" + "0.03,".repeat(1023) + "0.03]";
        }
        var buffer = ByteBuffer.allocate(1024 * Float.BYTES).order(ByteOrder.LITTLE_ENDIAN);
        IntStream.range(0, 1024).forEach(i -> buffer.putFloat(0.03f));
        return "\"" + Base64.getEncoder().encodeToString(buffer.array()) + "\"";
    }
}
