package br.com.orlandoburli.authserver;

import java.util.Set;
import java.util.function.Consumer;

import org.springaicommunity.mcp.security.authorizationserver.config.McpAuthorizationServerConfigurer;
import org.springframework.security.config.Customizer;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientRegistrationAuthenticationContext;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientRegistrationAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientRegistrationAuthenticationValidator;
import org.springframework.stereotype.Component;

/**
 * Spring Security refuses a self-registering client that names any scope. An MCP client
 * needs the assistant's two, so those are allowed and nothing else.
 */
@Component
public class RegistrationScopes implements Customizer<McpAuthorizationServerConfigurer> {

    private static final Set<String> ALLOWED = Set.of("procurement.read", "procurement.ask");

    @Override
    public void customize(McpAuthorizationServerConfigurer mcp) {
        Consumer<OAuth2ClientRegistrationAuthenticationContext> scopes = this::check;
        mcp.dynamicClientRegistrationValidator(
                OAuth2ClientRegistrationAuthenticationValidator.DEFAULT_REDIRECT_URI_VALIDATOR
                    .andThen(OAuth2ClientRegistrationAuthenticationValidator.DEFAULT_JWK_SET_URI_VALIDATOR)
                    .andThen(scopes));
    }

    private void check(OAuth2ClientRegistrationAuthenticationContext context) {
        OAuth2ClientRegistrationAuthenticationToken authentication = context.getAuthentication();
        var requested = authentication.getClientRegistration().getScopes();
        if (requested != null && !ALLOWED.containsAll(requested)) {
            throw new OAuth2AuthenticationException(OAuth2ErrorCodes.INVALID_SCOPE);
        }
    }
}
