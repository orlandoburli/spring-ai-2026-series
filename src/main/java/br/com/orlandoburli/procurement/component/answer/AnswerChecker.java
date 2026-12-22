package br.com.orlandoburli.procurement.component.answer;

import java.util.List;
import java.util.function.Supplier;

import jakarta.validation.Validator;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.Confidence;
import br.com.orlandoburli.procurement.model.chat.RetrievedSources;

/** The rules an answer has to follow: Bean Validation first, then its citations. */
@Component
@Profile("!worker")
public class AnswerChecker {

    private final Validator validator;
    private final CitationMatcher citations;

    public AnswerChecker(Validator validator, CitationMatcher citations) {
        this.validator = validator;
        this.citations = citations;
    }

    List<String> problems(Answer answer, Supplier<RetrievedSources> sources) {
        List<String> violations = validator.validate(answer).stream()
            .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
            .sorted()
            .toList();
        return violations.isEmpty() ? citationProblems(answer, sources.get()) : violations;
    }

    /**
     * A citation of something the app did not retrieve is a broken rule like any other, and
     * so is high confidence with no source at all.
     */
    private List<String> citationProblems(Answer answer, RetrievedSources sources) {
        if (answer.confidence() == Confidence.HIGH && answer.citations().isEmpty()) {
            return List.of("confidence is HIGH but there are no citations: cite the documents used, "
                    + "or set confidence to LOW if the documents do not answer the question");
        }
        return answer.citations().stream()
            .filter(citation -> !citations.matches(citation, sources))
            .map(citation -> "citation \"%s, %s\" is not in the documents provided"
                .formatted(citation.document(), citation.reference()))
            .toList();
    }
}
