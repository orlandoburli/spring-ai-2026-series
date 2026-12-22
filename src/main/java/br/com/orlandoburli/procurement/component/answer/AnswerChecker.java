package br.com.orlandoburli.procurement.component.answer;

import java.util.List;

import jakarta.validation.Validator;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.chat.Answer;

/** The rules a schema cannot express, checked with Bean Validation. */
@Component
@Profile("!worker")
public class AnswerChecker {

    private final Validator validator;

    public AnswerChecker(Validator validator) {
        this.validator = validator;
    }

    public List<String> problems(Answer answer) {
        return validator.validate(answer).stream()
            .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
            .sorted()
            .toList();
    }
}
