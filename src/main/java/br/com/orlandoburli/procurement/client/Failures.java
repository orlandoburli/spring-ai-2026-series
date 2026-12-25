package br.com.orlandoburli.procurement.client;

import com.openai.errors.InternalServerException;
import com.openai.errors.NotFoundException;
import com.openai.errors.OpenAIIoException;
import com.openai.errors.OpenAIRetryableException;
import com.openai.errors.PermissionDeniedException;
import com.openai.errors.RateLimitException;

/** Which provider failures are worth another try, or another model. */
final class Failures {

    private Failures() {
    }

    static boolean transientOne(Throwable failure) {
        return failure instanceof RateLimitException || failure instanceof InternalServerException
                || failure instanceof OpenAIIoException || failure instanceof OpenAIRetryableException;
    }

    static ModelUnavailableException unavailable(Throwable cause) {
        return new ModelUnavailableException(cause);
    }

    /** The model, not the request, is the problem. */
    static boolean modelUnavailable(Throwable failure) {
        return transientOne(failure) || failure instanceof NotFoundException
                || failure instanceof PermissionDeniedException;
    }
}
