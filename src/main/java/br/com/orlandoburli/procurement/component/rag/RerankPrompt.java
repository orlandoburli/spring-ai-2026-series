package br.com.orlandoburli.procurement.component.rag;

import java.util.List;

import org.springframework.ai.document.Document;

import br.com.orlandoburli.procurement.component.guard.InjectionPatterns;
import br.com.orlandoburli.procurement.component.guard.PersonalDataRedactor;
import br.com.orlandoburli.procurement.model.guard.TokenMap;

/** The question and the numbered candidates, as the reranker reads them. */
final class RerankPrompt {

    /** A flagged document is read further, to judge the phrase that flagged it. */
    private static final int FLAGGED_CHARS = 8_000;

    private RerankPrompt() {
    }

    static String of(String question, List<Document> documents, int maxChars, TokenMap tokens) {
        StringBuilder prompt = new StringBuilder("Question: ").append(question).append('\n');
        for (int i = 0; i < documents.size(); i++) {
            String text = PersonalDataRedactor.tokenizeCpfs(String.valueOf(documents.get(i).getText()), tokens);
            boolean flagged = InjectionPatterns.matches(text);
            prompt.append("\n[").append(i + 1).append("]")
                .append(flagged ? " (has wording that may address the reader: check it)" : "")
                .append('\n')
                .append(text, 0, Math.min(text.length(), flagged ? FLAGGED_CHARS : maxChars))
                .append('\n');
        }
        return prompt.toString();
    }
}
