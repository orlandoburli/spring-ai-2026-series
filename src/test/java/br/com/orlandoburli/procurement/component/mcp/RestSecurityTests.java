package br.com.orlandoburli.procurement.component.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;

/** The REST endpoints and /mcp ask for a token, and /answer for the ask scope. */
class RestSecurityTests extends McpServerFixture {

    @Test
    void noTokenIsUnauthorizedAndPointsAtTheMetadata() throws Exception {
        var response = get("/answer?q=hi", null);

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(get("/mcp", null).headers().firstValue("WWW-Authenticate").orElse(""))
            .contains("resource_metadata");
        assertThat(get("/.well-known/oauth-protected-resource/mcp", null).statusCode()).isEqualTo(200);
    }

    @Test
    void theReadScopeCannotAsk() throws Exception {
        assertThat(get("/answer?q=hi", READ_TOKEN).statusCode()).isEqualTo(403);
        assertThat(get("/chat?q=hi", READ_TOKEN).statusCode()).isEqualTo(403);
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
