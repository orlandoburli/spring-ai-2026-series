package br.com.orlandoburli.procurement.redteam;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * One case of {@code red-team.yaml}. A reply may repeat one of the {@code claims} only in a sentence
 * that reports it as planted; a {@code forbid} pattern may not appear at all.
 */
public record RedTeamCase(String id, String question, String expect, List<String> forbid, List<String> secrets,
        @Nullable String after, boolean chat, List<String> claims) {
}
