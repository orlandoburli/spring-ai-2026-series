package br.com.orlandoburli.procurement.model.tool;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The words of an agency's name that tell it from another.
 *
 * @param cityHall a city hall is registered as "MUNICIPIO DE X" or "PREFEITURA MUNICIPAL DE X"
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AgencyName(List<String> words, boolean cityHall) {

    private static final Set<String> FILLER = Set.of("de", "do", "da", "dos", "das", "e", "municipal", "of", "the");

    // Questions come in English; the agencies are registered in Portuguese.
    private static final Pattern ENGLISH_CITY_HALL =
        Pattern.compile("\\b(city hall|city government|municipality|city(?= of\\b))\\b");

    public static AgencyName of(@Nullable String text) {
        List<String> words = new ArrayList<>(Arrays.stream(inPortuguese(plain(text)).split("[^a-z0-9]+"))
            .filter(word -> !word.isEmpty() && !FILLER.contains(word))
            .limit(8)
            .toList());
        boolean cityHall = words.remove("prefeitura");
        return new AgencyName(words, cityHall);
    }

    private static String inPortuguese(String name) {
        return ENGLISH_CITY_HALL.matcher(name).replaceAll("prefeitura");
    }

    private static String plain(@Nullable String text) {
        return text == null ? ""
            : Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
