package br.com.orlandoburli.procurement.model.tool;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * The words of an agency's name that tell it from another.
 *
 * @param cityHall a city hall is registered as "MUNICIPIO DE X" or "PREFEITURA MUNICIPAL DE X"
 */
public record AgencyName(List<String> words, boolean cityHall) {

    private static final Set<String> FILLER = Set.of("de", "do", "da", "dos", "das", "e", "municipal");

    public static AgencyName of(@Nullable String text) {
        List<String> words = new ArrayList<>(Arrays.stream(plain(text).split("[^a-z0-9]+"))
            .filter(word -> !word.isEmpty() && !FILLER.contains(word))
            .limit(8)
            .toList());
        boolean cityHall = words.remove("prefeitura");
        return new AgencyName(words, cityHall);
    }

    private static String plain(@Nullable String text) {
        return text == null ? ""
            : Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
