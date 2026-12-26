package br.com.orlandoburli.procurement.config;

import org.springaicommunity.mcp.security.server.config.McpServerOAuth2Configurer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.IpAddressAuthorizationManager;

import jakarta.servlet.DispatcherType;

/**
 * Every endpoint is an OAuth 2.1 resource server. Lookups need the read scope (checked per
 * tool), anything that spends model money needs ask, and what is not listed is denied.
 */
@Configuration(proxyBeanMethods = false)
@Profile("!worker & !ingest")
@EnableMethodSecurity
public class SecurityConfiguration {

    @Bean
    SecurityFilterChain api(HttpSecurity http, JwtDecoder decoder,
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer) throws Exception {
        return http
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                .requestMatchers("/actuator/health", "/actuator/prometheus").permitAll()
                // Every client's balance: only from inside the container (make budget).
                .requestMatchers("/actuator/allowances").access(IpAddressAuthorizationManager.hasIpAddress("127.0.0.1"))
                .requestMatchers("/answer/**", "/chat", "/sessions/**").hasAuthority(Scopes.ASK)
                .requestMatchers("/mcp").authenticated()
                .anyRequest().denyAll())
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // Publishes the protected resource metadata, so a client finds the authorization server.
            .with(McpServerOAuth2Configurer.mcpServerOAuth2(),
                    mcp -> mcp.authorizationServer(issuer).jwtDecoder(decoder))
            .build();
    }
}
