package br.com.orlandoburli.procurement.rag;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Exact references in a question: PNCP control numbers and article numbers. */
final class References {

    // 00394460000141-2-000123/2026
    private static final Pattern CONTROL_NUMBER = Pattern.compile("\\b\\d{14}-\\d-\\d{6}/\\d{4}\\b");

    // "art. 75", "Art 6º", "artigo 44-A", "artigos 75"
    private static final Pattern ARTICLE =
            Pattern.compile("(?i)\\bart(?:\\.|igos?)?\\s*(\\d{1,3})(?!\\d)(?:º|°)?(?:-([A-Z])\\b)?");

    record ArticleRef(int number, @Nullable String suffix) {
    }

    private References() {
    }

    static Set<String> controlNumbers(String text) {
        Set<String> numbers = new LinkedHashSet<>();
        Matcher m = CONTROL_NUMBER.matcher(text);
        while (m.find()) {
            numbers.add(m.group());
        }
        return numbers;
    }

    static Set<ArticleRef> articles(String text) {
        Set<ArticleRef> articles = new LinkedHashSet<>();
        Matcher m = ARTICLE.matcher(text);
        while (m.find()) {
            String suffix = m.group(2) == null ? null : m.group(2).toUpperCase(Locale.ROOT);
            articles.add(new ArticleRef(Integer.parseInt(m.group(1)), suffix));
        }
        return articles;
    }
}
