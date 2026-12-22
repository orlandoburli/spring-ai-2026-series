package br.com.orlandoburli.procurement.controller;

import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;

import br.com.orlandoburli.procurement.component.chat.SessionIds;

/** Reads the conversation id of a request and sends it back, a new one when there was none. */
final class SessionHeader {

    private SessionHeader() {
    }

    static String resolve(@Nullable String header, HttpServletResponse response) {
        String sessionId = SessionIds.resolve(header);
        response.setHeader(SessionIds.HEADER, sessionId);
        return sessionId;
    }
}
