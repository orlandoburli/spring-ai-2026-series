package br.com.orlandoburli.procurement.service;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;

/** Replies and a client without advisors. */
final class AnswerFixtures {

    static final String VALID = """
        {"text":"The tender can be waived in the cases of art. 75.",
         "citations":[{"document":"Brazilian Law 14.133/2021","reference":"art. 75"}],
         "confidence":"HIGH"}""";

    /** Matches the schema, but breaks a business rule: the text is blank. */
    static final String BLANK_TEXT = """
        {"text":" ","citations":[],"confidence":"LOW"}""";

    static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private AnswerFixtures() {
    }

    static ChatClient client(ChatModel model) {
        return ChatClient.builder(model).build();
    }
}
