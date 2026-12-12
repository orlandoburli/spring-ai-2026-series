package br.com.orlandoburli.procurement.chat;

import java.util.List;

import jakarta.validation.Validator;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.StructuredOutputValidationAdvisor;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.stereotype.Service;

import tools.jackson.core.JacksonException;

/**
 * Asks for an {@link Answer} and checks it in two layers: the schema advisor checks the
 * shape of the JSON, and Bean Validation checks the content. Each layer retries once, so
 * one question costs at most four model calls.
 */
@Service
class AnswerService {

    private static final int MAX_ATTEMPTS = 2;

    private final ChatClient chat;
    private final Validator validator;

    // Added per request, not as a default advisor: it does not support streaming, and
    // /chat uses the same ChatClient. Spring AI's default is three retries.
    private final StructuredOutputValidationAdvisor schemaValidation = StructuredOutputValidationAdvisor.builder()
        .outputType(Answer.class)
        .maxRepeatAttempts(1)
        .build();

    AnswerService(ChatClient chat, Validator validator) {
        this.chat = chat;
        this.validator = validator;
    }

    Answer answer(String question, String model) {
        String prompt = question;
        for (int attempt = 1; ; attempt++) {
            List<String> problems;
            try {
                Answer answer = ask(prompt, model);
                if (answer == null) {
                    problems = List.of("the reply was empty");
                }
                else {
                    problems = violations(answer);
                    if (problems.isEmpty()) {
                        return answer;
                    }
                }
            }
            catch (JacksonException e) {
                problems = List.of("the reply was not JSON matching the schema");
            }
            if (attempt == MAX_ATTEMPTS) {
                throw new InvalidAnswerException(problems);
            }
            prompt = question + "\n\nYour previous answer broke these rules: "
                + String.join("; ", problems) + ". Answer again and fix them.";
        }
    }

    private @Nullable Answer ask(String prompt, String model) {
        return chat.prompt()
            .user(prompt)
            .options(ChatOptions.builder().model(model))
            .advisors(schemaValidation)
            .call()
            .entity(Answer.class, spec -> spec.useProviderStructuredOutput());
    }

    private List<String> violations(Answer answer) {
        return validator.validate(answer).stream()
            .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
            .sorted()
            .toList();
    }
}
