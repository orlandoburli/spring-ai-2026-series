package br.com.orlandoburli.procurement.controller;

import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import br.com.orlandoburli.procurement.component.ratelimit.Allowance;
import br.com.orlandoburli.procurement.component.security.CurrentClient;
import br.com.orlandoburli.procurement.model.chat.AskResponseV2;

/** Tells a version 2 client what is left of its hour, after this question was charged. */
@RestControllerAdvice
@Profile("!worker")
public class AllowanceHeader implements ResponseBodyAdvice<Object> {

    public static final String NAME = "X-Allowance-Remaining-USD";

    private final Allowance allowance;
    private final CurrentClient client;

    public AllowanceHeader(Allowance allowance, CurrentClient client) {
        this.allowance = allowance;
        this.client = client;
    }

    @Override
    public boolean supports(MethodParameter type, Class<? extends HttpMessageConverter<?>> converter) {
        return true;
    }

    @Override
    public @Nullable Object beforeBodyWrite(@Nullable Object body, MethodParameter type, MediaType content,
            Class<? extends HttpMessageConverter<?>> converter, ServerHttpRequest request,
            ServerHttpResponse response) {
        if (body instanceof AskResponseV2) {
            response.getHeaders().set(NAME, allowance.remainingUsd(client.id()).toPlainString());
        }
        return body;
    }
}
