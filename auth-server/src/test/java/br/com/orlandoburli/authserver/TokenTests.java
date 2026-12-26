package br.com.orlandoburli.authserver;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = { "CLI_CLIENT_SECRET=cli-test", "WATCHER_CLIENT_SECRET=watcher-test",
        "ASSISTANT_CLIENT_SECRET=assistant-test", "AUTH_USER_PASSWORD=user-test" })
@AutoConfigureMockMvc
class TokenTests {

    @Autowired
    MockMvc mvc;

    @Test
    void aClientCredentialsTokenNamesTheClientAndItsScopes() throws Exception {
        String body = mvc.perform(post("/oauth2/token").with(httpBasic("cli", "cli-test"))
                .param("grant_type", "client_credentials")
                .param("scope", "procurement.read procurement.ask"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        String payload = JsonPath.<String>read(body, "$.access_token").split("\\.")[1];
        String claims = new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8);
        assertThat(JsonPath.<String>read(claims, "$.client_id")).isEqualTo("cli");
        assertThat(claims).contains("procurement.read", "procurement.ask", "http://localhost:9000");
    }

    @Test
    void theWatcherCannotAskForTheAskScope() throws Exception {
        mvc.perform(post("/oauth2/token").with(httpBasic("watcher", "watcher-test"))
                .param("grant_type", "client_credentials")
                .param("scope", "procurement.ask"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("invalid_scope"));
    }

    @Test
    void aWrongSecretIsRefused() throws Exception {
        mvc.perform(post("/oauth2/token").with(httpBasic("cli", "wrong"))
                .param("grant_type", "client_credentials"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void anInteractiveClientCanRegisterItself() throws Exception {
        mvc.perform(post("/oauth2/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"client_name": "inspector", "redirect_uris": ["http://localhost:6274/oauth/callback"],
                 "grant_types": ["authorization_code", "refresh_token"], "response_types": ["code"],
                 "token_endpoint_auth_method": "none", "scope": "procurement.read procurement.ask"}"""))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.client_id").isNotEmpty());
    }

    @Test
    void aRegisteringClientCannotAskForOtherScopes() throws Exception {
        mvc.perform(post("/oauth2/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"client_name": "greedy", "redirect_uris": ["http://localhost:6274/oauth/callback"],
                 "scope": "watcher.review"}"""))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("invalid_scope"));
    }

    @Test
    void publishesItsMetadata() throws Exception {
        mvc.perform(get("/.well-known/oauth-authorization-server"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.issuer").value("http://localhost:9000"))
            .andExpect(jsonPath("$.registration_endpoint").value("http://localhost:9000/oauth2/register"));
    }
}
