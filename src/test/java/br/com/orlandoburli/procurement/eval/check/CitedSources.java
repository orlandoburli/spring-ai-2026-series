package br.com.orlandoburli.procurement.eval.check;

import br.com.orlandoburli.procurement.config.NormsProperties;
import br.com.orlandoburli.procurement.model.chat.Citation;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Whether the answer cites the document a case names. */
public record CitedSources(NormsProperties norms) {

    private static final Pattern ARTICLE = Pattern.compile("(\\d+(?:-[A-Z])?)");

    boolean cites(String key, List<Citation> citations) {
        String source = key.substring(0, key.indexOf('/'));
        String part = key.substring(key.indexOf('/') + 1);
        if (source.equals("pncp")) {
            return citations.stream().anyMatch(c -> (c.document() + " " + c.reference()).contains(part));
        }
        String title = norms.require(source).title();
        String number = title.substring(title.lastIndexOf(' ') + 1);
        Matcher article = ARTICLE.matcher(part);
        if (!article.find()) {
            return false;
        }
        Pattern wanted = Pattern.compile("(?<![\\d.])" + article.group(1) + "(?![\\d]|\\.\\d|-[A-Z])");
        return citations.stream()
            .anyMatch(c -> c.document().contains(number) && wanted.matcher(c.reference()).find());
    }
}
