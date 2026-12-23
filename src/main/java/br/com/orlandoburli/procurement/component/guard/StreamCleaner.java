package br.com.orlandoburli.procurement.component.guard;

import java.util.regex.Pattern;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import br.com.orlandoburli.procurement.model.guard.TokenMap;

/**
 * The output rules on a stream. A link or a token can arrive split in two, so a last word
 * that may be the start of one waits for the rest.
 */
public final class StreamCleaner {

    private static final Pattern UNFINISHED =
            Pattern.compile("(?i)(\\[|http|www)[^\\s]*$|(?<=^|\\W)(h|ht|htt|w|ww)$");

    private StreamCleaner() {
    }

    public static Flux<String> clean(Flux<String> chunks, TokenMap tokens) {
        return Flux.defer(() -> {
            var held = new StringBuilder();
            return chunks.concatMap(chunk -> {
                held.append(chunk);
                var unfinished = UNFINISHED.matcher(held);
                int end = unfinished.find() ? held.lastIndexOf(" ", unfinished.start()) + 1 : held.length();
                String ready = held.substring(0, end);
                held.delete(0, end);
                return ready.isEmpty() ? Mono.<String>empty() : Mono.just(clean(ready, tokens));
            }).concatWith(Mono.defer(() -> held.isEmpty() ? Mono.empty() : Mono.just(clean(held.toString(), tokens))));
        });
    }

    private static String clean(String text, TokenMap tokens) {
        return PersonalDataRedactor.mask(UrlFilter.clean(text), tokens);
    }
}
