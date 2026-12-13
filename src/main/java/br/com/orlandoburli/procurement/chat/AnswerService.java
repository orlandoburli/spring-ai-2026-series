package br.com.orlandoburli.procurement.chat;

import java.util.List;

import jakarta.validation.Validator;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.client.advisor.StructuredOutputValidationAdvisor;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.document.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import tools.jackson.core.JacksonException;

/**
 * Asks for an {@link Answer} and checks it in two layers: the schema advisor checks the
 * shape of the JSON, and Bean Validation checks the content, including that every citation
 * points at a retrieved document. Each layer retries once, so one question costs at most
 * four model calls.
 */
@Service
@Profile("!worker")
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
        // Sent apart from the question, so the search runs on the question alone.
        @Nullable String feedback = null;
        for (int attempt = 1; ; attempt++) {
            List<String> problems;
            try {
                ResponseEntity<ChatResponse, Answer> reply = ask(question, feedback, model);
                Answer answer = reply.entity();
                if (answer == null) {
                    problems = List.of("the reply was empty");
                }
                else {
                    problems = violations(answer);
                    if (problems.isEmpty()) {
                        problems = unknownCitations(answer, reply.response());
                    }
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
            feedback = "Your previous answer broke these rules: "
                + String.join("; ", problems) + ". Answer again and fix them.";
        }
    }

    private ResponseEntity<ChatResponse, Answer> ask(String question, @Nullable String feedback, String model) {
        var request = chat.prompt();
        if (feedback != null) {
            request.messages(new SystemMessage(feedback));
        }
        return request
            .user(question)
            .options(ChatOptions.builder().model(model))
            .advisors(schemaValidation)
            .call()
            .responseEntity(Answer.class, spec -> spec.useProviderStructuredOutput());
    }

    /** A citation of something the app did not retrieve is a broken rule like any other. */
    private List<String> unknownCitations(Answer answer, @Nullable ChatResponse response) {
        List<Document> retrieved = response == null ? null
            : response.getMetadata().get(RetrievalAugmentationAdvisor.DOCUMENT_CONTEXT);
        RetrievedSources sources = RetrievedSources.of(retrieved == null ? List.of() : retrieved);
        return answer.citations().stream()
            .filter(citation -> !sources.contains(citation))
            .map(citation -> "citation \"%s, %s\" is not in the documents provided"
                .formatted(citation.document(), citation.reference()))
            .toList();
    }

    private List<String> violations(Answer answer) {
        return validator.validate(answer).stream()
            .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
            .sorted()
            .toList();
    }
}
