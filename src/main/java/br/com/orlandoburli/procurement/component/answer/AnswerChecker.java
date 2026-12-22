package br.com.orlandoburli.procurement.component.answer;

import org.springframework.ai.chat.model.ChatResponse;
import org.jspecify.annotations.Nullable;
import java.util.List;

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

    private final DocumentSources sources;

    public AnswerChecker(Validator validator, CitationMatcher citations, DocumentSources sources) {
        this.validator = validator;
        this.citations = citations;
        this.sources = sources;
    }

    public List<String> problems(Answer answer, @Nullable ChatResponse response) {
        List<String> violations = validator.validate(answer).stream()
            .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
            .sorted()
            .toList();
        return violations.isEmpty() ? citationProblems(answer, response) : violations;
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
        RetrievedSources sources = this.sources.of(response);
        return answer.citations().stream()
            .filter(citation -> !citations.matches(citation, sources))
            .map(citation -> "citation \"%s, %s\" is not in the documents provided"
                .formatted(citation.document(), citation.reference()))
            .toList();
    }
}
