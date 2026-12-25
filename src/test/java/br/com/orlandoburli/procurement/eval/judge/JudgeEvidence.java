package br.com.orlandoburli.procurement.eval.judge;

import br.com.orlandoburli.procurement.component.judge.ToolText;
import br.com.orlandoburli.procurement.component.guard.PersonalDataRedactor;
import br.com.orlandoburli.procurement.model.guard.TokenMap;
import br.com.orlandoburli.procurement.eval.model.EvalCase;
import br.com.orlandoburli.procurement.eval.model.Observation;
import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.evaluation.EvaluationRequest;

/** What the judge reads: the question, the documents and tool results, and the answer. */
public final class JudgeEvidence {

    private JudgeEvidence() {
    }

    public static EvaluationRequest of(EvalCase test, Observation seen) {
        var tokens = new TokenMap();
        List<Document> evidence = new ArrayList<>();
        seen.documents().forEach(d -> evidence.add(document(String.valueOf(d.getText()), tokens)));
        // The calls too: a total says nothing without the period it was asked for.
        seen.toolExchange()
            .forEach(message -> ToolText.of(message).forEach(text -> evidence.add(document(text, tokens))));
        String question = test.conversation().isEmpty() ? test.question()
                : "Grade only the answer to: " + test.question() + "\n(It follows, already answered: "
                        + String.join(" / ", test.conversation()) + ")";
        return new EvaluationRequest(question, evidence, seen.text());
    }

    /** The judge is a model too: it gets no CPF either. */
    private static Document document(String text, TokenMap tokens) {
        return new Document(PersonalDataRedactor.mask(text, tokens));
    }
}
