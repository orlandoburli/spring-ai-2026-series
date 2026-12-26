package br.com.orlandoburli.watcher.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/** The card is public, as discovery requires. Tasks need a token with watcher.review. */
@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {

    public static final String SCOPE = "watcher.review";

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
            .authorizeHttpRequests(requests -> requests
                .requestMatchers("/.well-known/agent-card.json", "/actuator/health").permitAll()
                .anyRequest().hasAuthority("SCOPE_" + SCOPE))
            .oauth2ResourceServer(server -> server.jwt(jwt -> { }))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.disable())
            .build();
    }
}
