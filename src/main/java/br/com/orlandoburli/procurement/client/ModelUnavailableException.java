package br.com.orlandoburli.procurement.client;

/** Neither the answering model nor the fallback replied. */
public class ModelUnavailableException extends RuntimeException {

    ModelUnavailableException(Throwable cause) {
        super("The model provider is unavailable. Try again shortly.", cause);
    }
}
