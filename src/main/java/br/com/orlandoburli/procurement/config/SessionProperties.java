package br.com.orlandoburli.procurement.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * When a conversation is compacted and how much of it stays word for word.
 *
 * @param compactAfterTurns turns that trigger a compaction
 * @param keepTurns newest turns kept as they are; the older ones become a summary
 */
@ConfigurationProperties("assistant.session")
public record SessionProperties(
        @DefaultValue("20") int compactAfterTurns,
        @DefaultValue("10") int keepTurns) {
}
