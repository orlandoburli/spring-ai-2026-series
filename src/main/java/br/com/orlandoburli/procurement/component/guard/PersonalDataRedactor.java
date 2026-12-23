package br.com.orlandoburli.procurement.component.guard;

import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import br.com.orlandoburli.procurement.model.guard.TokenMap;

/** Puts CPFs, e-mail addresses and phone numbers behind tokens. A CNPJ is not personal data. */
public final class PersonalDataRedactor {

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    private static final Pattern CPF = Pattern.compile(
            "(?<![\\d./-])\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}(?![\\d/-]|\\.\\d)");

    /** Brazilian numbers: with +55, with the area code, or a mobile with its hyphen. */
    private static final Pattern PHONE = Pattern.compile("(?<![\\w./-])(?:\\+55\\s?\\(?\\d{2}\\)?\\s?9?\\d{4}[- ]?\\d{4}"
            + "|\\(\\d{2}\\)\\s?9?\\d{4}[- ]?\\d{4}|\\d{2}\\s9?\\d{4}-\\d{4}|9\\d{4}-\\d{4}|[1-9]{2}9\\d{8})(?![\\d/-])");

    private static final Pattern CPF_TOKEN = Pattern.compile("\\[CPF_\\d+]");

    private static final Pattern OTHER_TOKEN = Pattern.compile("\\[(EMAIL|PHONE)_\\d+]");

    private PersonalDataRedactor() {
    }

    /** For a question: every kind of personal data. */
    public static String tokenize(String text, TokenMap tokens) {
        String result = replace(EMAIL, text, m -> tokens.token("EMAIL", m.group(), m.group()));
        result = tokenizeCpfs(result, tokens);
        return replace(PHONE, result, m -> tokens.token("PHONE", m.group(), m.group()));
    }

    /** For documents and tool results, which publish CPFs of suppliers. */
    public static String tokenizeCpfs(String text, TokenMap tokens) {
        return replace(CPF, text, m -> {
            String digits = digits(m.group());
            return CpfNumbers.valid(digits) ? tokens.token("CPF", digits, m.group()) : m.group();
        });
    }

    /** For what leaves the app or is stored: tokens and any full CPF become the mask. */
    public static String mask(String text, TokenMap tokens) {
        String unmasked = replace(CPF_TOKEN, text, m -> {
            String value = tokens.value(m.group());
            return value == null ? m.group() : CpfNumbers.mask(digits(value));
        });
        return replace(CPF, unmasked, m -> {
            String digits = digits(m.group());
            return CpfNumbers.valid(digits) ? CpfNumbers.mask(digits) : m.group();
        });
    }

    /**
     * For the session: numbers are per request, so a stored token would later point at
     * someone else. A CPF keeps its mask; other tokens lose their number.
     */
    public static String forStorage(String text, TokenMap tokens) {
        return OTHER_TOKEN.matcher(mask(text, tokens)).replaceAll("[$1]");
    }

    public static boolean hasCpfToken(String text) {
        return CPF_TOKEN.matcher(text).find();
    }

    private static String digits(String value) {
        return value.replaceAll("\\D", "");
    }

    private static String replace(Pattern pattern, String text, Function<MatchResult, String> replacement) {
        return pattern.matcher(text).replaceAll(match -> Matcher.quoteReplacement(replacement.apply(match)));
    }
}
