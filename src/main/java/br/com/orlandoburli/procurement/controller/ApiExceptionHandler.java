package br.com.orlandoburli.procurement.controller;

import br.com.orlandoburli.procurement.service.BudgetExceededException;
import br.com.orlandoburli.procurement.client.ModelUnavailableException;
import com.openai.errors.OpenAIException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import br.com.orlandoburli.procurement.exception.InvalidAnswerException;
import br.com.orlandoburli.procurement.exception.InvalidDecisionsException;
import br.com.orlandoburli.procurement.exception.InvalidSessionIdException;
import br.com.orlandoburli.procurement.exception.PendingNotFoundException;
import br.com.orlandoburli.procurement.exception.ToolLimitException;
import br.com.orlandoburli.procurement.exception.UnknownModelException;

/** The status of each error of the two endpoints. */
@RestControllerAdvice
@Profile("!worker")
public class ApiExceptionHandler {

    @ExceptionHandler({ UnknownModelException.class, InvalidSessionIdException.class,
            InvalidDecisionsException.class })
    public ProblemDetail badRequest(RuntimeException e) {
        return problem(HttpStatus.BAD_REQUEST, e);
    }

    @ExceptionHandler
    public ProblemDetail pendingNotFound(PendingNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, e);
    }

    @ExceptionHandler({ ToolLimitException.class, InvalidAnswerException.class })
    public ProblemDetail badGateway(RuntimeException e) {
        return problem(HttpStatus.BAD_GATEWAY, e);
    }

    @ExceptionHandler
    public ProblemDetail overBudget(BudgetExceededException e) {
        return problem(HttpStatus.TOO_MANY_REQUESTS, e);
    }

    @ExceptionHandler
    public ProblemDetail providerDown(ModelUnavailableException e) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, e);
    }

    /** A provider failure with nothing to degrade to, such as the search's embedding. */
    @ExceptionHandler
    public ProblemDetail providerFailed(OpenAIException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The model provider is unavailable. Try again shortly.");
    }

    private static ProblemDetail problem(HttpStatus status, RuntimeException e) {
        return ProblemDetail.forStatusAndDetail(status, e.getMessage());
    }
}
