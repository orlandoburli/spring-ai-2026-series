package br.com.orlandoburli.procurement.component.security;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/** The OAuth client behind the request this thread works for. */
@Component
public class CurrentClient {

    /** Work with no token: tests, the evaluation and background jobs. */
    public static final String LOCAL = "local";

    public String id() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            String client = jwt.getClaimAsString("client_id");
            return client == null ? jwt.getSubject() : client;
        }
        return LOCAL;
    }
}
