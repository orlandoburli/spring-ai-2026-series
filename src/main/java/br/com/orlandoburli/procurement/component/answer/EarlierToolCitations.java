package br.com.orlandoburli.procurement.component.answer;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.Citation;
import br.com.orlandoburli.procurement.model.chat.Confidence;
import br.com.orlandoburli.procurement.model.chat.RetrievedSources;

/**
 * A model that reads "I started the download" in the history may cite that call instead of
 * making it again. The citation cannot be checked against this question, so it is removed
 * and the answer goes out with low confidence, not as an error.
 */
@Component
public class EarlierToolCitations {

    private final CitationMatcher citations;
    private final ToolSources toolSources;

    public EarlierToolCitations(CitationMatcher citations, ToolSources toolSources) {
        this.citations = citations;
        this.toolSources = toolSources;
    }

    /**
     * The answer without its citations of calls made in earlier turns. It is the same answer
     * when it has none. A call that never ran stays, and the checks still reject it.
     */
    Answer remove(Answer answer, RetrievedSources current, List<Message> prompt) {
        // The prompt holds the history of the session as well as this question's calls.
        RetrievedSources asked = toolSources.add(new RetrievedSources(Set.of(), Map.of(), Set.of()), prompt);
        List<Citation> kept = answer.citations()
            .stream()
            .filter(citation -> !"TOOL".equalsIgnoreCase(citation.document().strip())
                    || citations.matches(citation, current) || !citations.matches(citation, asked))
            .toList();
        return kept.size() == answer.citations().size() ? answer
                : new Answer(answer.text(), kept, Confidence.LOW, answer.caveat());
    }
}
