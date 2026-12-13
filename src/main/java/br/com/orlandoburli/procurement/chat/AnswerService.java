package br.com.orlandoburli.procurement.chat;

import java.util.List;

import jakarta.validation.Validator;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.client.advisor.StructuredOutputValidationAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.document.Document;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import tools.jackson.core.JacksonException;

/**
 * Asks for an {@link Answer} and checks it in two layers: the schema advisor checks the
 * shape of the JSON, and Bean Validation checks the content, including that every citation
 * points at a retrieved document. Each layer retries once, so one question costs at most
 * four model calls.
 *
 * <p>The session keeps one turn per question: the question and the text of the answer that
 * passed. A rejected attempt, or a question that gets no valid answer, leaves nothing.
 */
@Service
@Profile("!worker")
class AnswerService {

    private static final int MAX_ATTEMPTS = 2;

    private final ChatClient chat;
    private final Validator validator;
    private final SessionService sessions;
    private final ConversationMemory memory;
    private final SessionLock locks;

    // Added per request, not as a default advisor: it does not support streaming, and
    // /chat uses the same ChatClient. Spring AI's default is three retries.
    private final StructuredOutputValidationAdvisor schemaValidation = StructuredOutputValidationAdvisor.builder()
        .outputType(Answer.class)
        .maxRepeatAttempts(1)
        .build();

    AnswerService(ChatClient chat, Validator validator, SessionService sessions, ConversationMemory memory,
            SessionLock locks) {
        this.chat = chat;
        this.validator = validator;
        this.sessions = sessions;
        this.memory = memory;
        this.locks = locks;
    }

    Answer answer(String question, String model, String sessionId) {
        try (SessionLock.Lease lease = locks.acquire(sessionId)) {
            // Read here, not by the memory advisor, which would store every attempt.
            Answer answer = validAnswer(question, sessions.getActiveMessages(sessionId), model, sessionId);
            sessions.appendMessage(sessionId, new UserMessage(question));
            sessions.appendMessage(sessionId, new AssistantMessage(answer.text()));
            return answer;
        }
    }

    private Answer validAnswer(String question, List<Message> history, String model, String sessionId) {
        // Sent apart from the question, so the search runs on the question alone.
        @Nullable String feedback = null;
        for (int attempt = 1; ; attempt++) {
            List<String> problems;
            try {
                ResponseEntity<ChatResponse, Answer> reply = ask(question, history, feedback, model, sessionId);
                Answer answer = reply.entity();
                if (answer == null) {
                    problems = List.of("the reply was empty");
                }
                else {
                    problems = violations(answer);
                    if (problems.isEmpty()) {
                        problems = citationProblems(answer, reply.response());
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

    private ResponseEntity<ChatResponse, Answer> ask(String question, List<Message> history,
            @Nullable String feedback, String model, String sessionId) {
        var request = chat.prompt().messages(history);
        if (feedback != null) {
            request.messages(new SystemMessage(feedback));
        }
        return request
            .user(question)
            .options(ChatOptions.builder().model(model))
            .advisors(schemaValidation, memory.turns())
            .advisors(SessionAdvisors.session(sessionId))
            .call()
            .responseEntity(Answer.class, spec -> spec.useProviderStructuredOutput());
    }

    /**
     * A citation of something the app did not retrieve is a broken rule like any other, and
     * so is high confidence with no source at all.
     */
    private List<String> citationProblems(Answer answer, @Nullable ChatResponse response) {
        if (answer.confidence() == Confidence.HIGH && answer.citations().isEmpty()) {
            return List.of("confidence is HIGH but there are no citations: cite the documents used, "
                    + "or set confidence to LOW if the documents do not answer the question");
        }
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
