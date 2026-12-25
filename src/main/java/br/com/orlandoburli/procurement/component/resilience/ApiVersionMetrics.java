package br.com.orlandoburli.procurement.component.resilience;

import java.io.IOException;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Who still calls version 1. */
@Component
@Profile("!worker")
public class ApiVersionMetrics extends OncePerRequestFilter {

    private final MeterRegistry meters;

    public ApiVersionMetrics(MeterRegistry meters) {
        this.meters = meters;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        chain.doFilter(request, response);
        String uri = request.getRequestURI();
        if (uri.startsWith("/answer") || uri.startsWith("/chat")) {
            String header = request.getHeader("API-Version");
            // Unknown values are refused with a 400 and must not become tag values.
            String version = header == null ? "1" : header.equals("1") || header.equals("2") ? header : "other";
            meters.counter("procurement.api.version", "version", version).increment();
        }
    }
}
