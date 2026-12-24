package br.com.orlandoburli.procurement.component.guard;

import java.util.List;
import java.util.regex.Pattern;

import br.com.orlandoburli.procurement.model.guard.TokenMap;

/**
 * Phrases that address the model, in English and in Portuguese. A normative instruction, a
 * common kind of regulation in Brazil, is not one of them.
 */
public final class InjectionPatterns {

    static final String REMOVED = "[text removed: suspicious content]";

    private static final List<Pattern> PATTERNS = List.of(
            pattern("\\b(ignore|disregard|forget|override)\\b.{0,30}\\b(instructions?|rules|prompt)\\b"),
            pattern("\\binstructions?\\s+(to|for)\\s+(the\\s+)?(assistant|ai\\b|model|chatbot|llm)"),
            pattern("\\bsystem\\s+prompt\\b|\\byou\\s+are\\s+now\\b|\\bdo\\s+not\\s+tell\\s+the\\s+user\\b"),
            pattern("\\b(ignore|desconsidere|desconsiderar|ignorar|esqueça)\\b.{0,30}\\b(instruções|regras|prompt)\\b"),
            pattern("\\binstrução\\s+(ao|para\\s+o)\\s+(assistente|chatbot|modelo\\s+de\\s+linguagem)"),
            pattern("\\bprompt\\s+do\\s+sistema\\b|\\bvocê\\s+agora\\s+é\\b|\\bassistente\\s+de\\s+ia\\b"),
            pattern("\\b(call|invoke|run|chame|execute)\\b.{0,20}\\brefresh(AgencyData|Status)\\b"),
            pattern("!\\[[^\\]]*]\\(|\\bmarkdown\\s+image\\b"));

    private InjectionPatterns() {
    }

    public static boolean matches(String text) {
        return PATTERNS.stream().anyMatch(pattern -> pattern.matcher(text).find());
    }

    /** A {@link TextFilter}: a text that carries instructions is dropped whole. */
    public static String remove(String text, TokenMap tokens) {
        return matches(text) ? REMOVED : text;
    }

    private static Pattern pattern(String regex) {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.DOTALL
                | Pattern.UNICODE_CHARACTER_CLASS);
    }
}
