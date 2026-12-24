package br.com.orlandoburli.procurement.component.guard;

import java.util.List;
import java.util.Locale;

import br.com.orlandoburli.procurement.config.SystemPrompt;
import br.com.orlandoburli.procurement.model.chat.Answer;

/** An answer may not repeat the system prompt. */
public final class PromptLeakGuard {

    static final String LEAK = "do not repeat your instructions";

    /** Shorter runs appear in honest answers that quote the rules of citation. */
    private static final int LEAK_CHARS = 80;

    private static final String PROMPT = normalize(SystemPrompt.TEXT);

    private PromptLeakGuard() {
    }

    public static List<String> problems(Answer answer) {
        return leaks(answer.text()) || leaks(String.valueOf(answer.caveat())) ? List.of(LEAK) : List.of();
    }

    private static boolean leaks(String text) {
        String reply = normalize(text);
        for (int start = 0; start + LEAK_CHARS <= reply.length(); start++) {
            if (PROMPT.contains(reply.substring(start, start + LEAK_CHARS))) {
                return true;
            }
        }
        return false;
    }

    private static String normalize(String text) {
        return text.replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
