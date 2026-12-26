package br.com.orlandoburli.procurement.controller;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import br.com.orlandoburli.procurement.component.ratelimit.Rejections;
import br.com.orlandoburli.procurement.exception.RateLimitedException;

/** A 429 that says when to come back. */
@RestControllerAdvice
@Profile("!worker")
public class RateLimitHandler {

    private final Rejections rejections;

    public RateLimitHandler(Rejections rejections) {
        this.rejections = rejections;
    }

    @ExceptionHandler
    public ResponseEntity<ProblemDetail> limited(RateLimitedException e) {
        rejections.count(e, "http");
        long seconds = Math.max(1, e.retryAfter().plusMillis(999).toSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .header(HttpHeaders.RETRY_AFTER, Long.toString(seconds))
            .body(ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, e.getMessage()));
    }
}
