import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

/** A stand-in for the model provider that answers some calls with 429, 503 or silence. */
public class ChaosStub {

    static final int TOO_MANY = percent("CHAOS_429", 15);
    static final int UNAVAILABLE = percent("CHAOS_503", 10);
    static final int HANG = percent("CHAOS_HANG", 3);

    public static void main(String[] args) throws IOException {
        var server = HttpServer.create(new InetSocketAddress(8089), 0);
        server.createContext("/", ChaosStub::handle);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
    }

    static void handle(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        int roll = ThreadLocalRandom.current().nextInt(100);
        if (roll < TOO_MANY) {
            send(exchange, 429, "{\"error\":{\"message\":\"rate limited\"}}");
        }
        else if (roll < TOO_MANY + UNAVAILABLE) {
            send(exchange, 503, "{\"error\":{\"message\":\"unavailable\"}}");
        }
        else {
            sleep(roll < TOO_MANY + UNAVAILABLE + HANG ? 60_000 : ThreadLocalRandom.current().nextInt(50, 600));
            boolean embedding = exchange.getRequestURI().getPath().endsWith("/embeddings");
            send(exchange, 200, embedding ? StubReplies.embeddings(body) : StubReplies.chat(body));
        }
    }

    static void send(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    static int percent(String name, int otherwise) {
        return Integer.parseInt(System.getenv().getOrDefault(name, String.valueOf(otherwise)));
    }
}
