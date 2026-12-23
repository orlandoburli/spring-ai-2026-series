package br.com.orlandoburli.procurement.component.guard;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.guard.TokenMap;

/**
 * The real values behind a paused question's tokens, in memory only, for as long as the
 * pause lasts. After a restart they are gone, and the user has to type them again.
 */
@Component
@Profile("!worker")
public class TokenVault {

    private static final Duration TIME_TO_LIVE = Duration.ofMinutes(15);

    private final Map<String, TokenMap> maps = new ConcurrentHashMap<>();
    private final Map<String, Instant> expiry = new ConcurrentHashMap<>();

    public void keep(String pendingId, TokenMap tokens) {
        expiry.entrySet().stream()
            .filter(entry -> entry.getValue().isBefore(Instant.now()))
            .map(Map.Entry::getKey)
            .toList()
            .forEach(this::drop);
        maps.put(pendingId, tokens);
        expiry.put(pendingId, Instant.now().plus(TIME_TO_LIVE));
    }

    public TokenMap of(String pendingId) {
        // Lost in a restart: new values get numbers the paused conversation has not used.
        TokenMap tokens = maps.get(pendingId);
        return tokens == null ? new TokenMap(100) : tokens;
    }

    public void drop(String pendingId) {
        maps.remove(pendingId);
        expiry.remove(pendingId);
    }
}
