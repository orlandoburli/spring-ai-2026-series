package br.com.orlandoburli.procurement.component.guard;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * Removes links that do not lead to PNCP or to the law. A link, or an image the client
 * loads by itself, is how text would leave with the conversation in it.
 */
public final class UrlFilter {

    private static final Pattern MARKDOWN = Pattern.compile("(!?)\\[([^\\]]*)]\\(\\s*<?([^)\\s>]*)[^)]*\\)");

    private static final Pattern BARE = Pattern.compile("(?i)(?:\\bhttps?://|\\bwww\\.)[^\\s)\\]>\"']+");

    private UrlFilter() {
    }

    public static String clean(String text) {
        String links = MARKDOWN.matcher(text).replaceAll(match -> {
            if (allowed(match.group(3))) {
                return Matcher.quoteReplacement(match.group());
            }
            return match.group(1).isEmpty() ? Matcher.quoteReplacement(match.group(2)) : "";
        });
        return BARE.matcher(links)
            .replaceAll(match -> allowed(match.group()) ? Matcher.quoteReplacement(match.group()) : "");
    }

    private static boolean allowed(String url) {
        String host = host(url);
        return host != null && (host.equals("pncp.gov.br") || host.endsWith(".pncp.gov.br")
                || host.equals("www2.camara.leg.br"));
    }

    private static @Nullable String host(String url) {
        try {
            String host = URI.create(url.contains("://") ? url : "https://" + url).getHost();
            return host == null ? null : host.toLowerCase(Locale.ROOT);
        }
        catch (IllegalArgumentException e) {
            return null;
        }
    }
}
