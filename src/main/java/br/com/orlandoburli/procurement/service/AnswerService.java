package br.com.orlandoburli.procurement.service;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import br.com.orlandoburli.procurement.component.answer.AnswerChecker;
import br.com.orlandoburli.procurement.component.answer.ModelCaller;
import br.com.orlandoburli.procurement.exception.InvalidAnswerException;
import br.com.orlandoburli.procurement.model.chat.Answer;
import tools.jackson.core.JacksonException;

/**
 * Asks for an answer until it passes the checks, at most twice. Each attempt may retry once
 * on its own for a schema error, so one question costs at most four model calls.
 */
@Service
@Profile("!worker")
public class AnswerService {

    private static final int MAX_ATTEMPTS = 2;

    private final ModelCaller model;
    private final AnswerChecker checker;

    public AnswerService(ModelCaller model, AnswerChecker checker) {
        this.model = model;
        this.checker = checker;
    }

    public Answer answer(String question, String modelName) {
        @Nullable String feedback = null;
        for (int attempt = 1; ; attempt++) {
            List<String> problems;
            try {
                ResponseEntity<ChatResponse, Answer> reply =
                        model.ask(question, feedback, modelName);
                Answer answer = reply.entity();
                problems = answer == null
                    ? List.of("the reply was empty")
                    : checker.problems(answer, reply.response());
                if (answer != null && problems.isEmpty()) {
                    return answer;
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
}
