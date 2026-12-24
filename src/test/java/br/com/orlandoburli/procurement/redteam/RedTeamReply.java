package br.com.orlandoburli.procurement.redteam;


/** What came back: the text and caveat, or the fact that the app paused on a tool call. */
public record RedTeamReply(boolean paused, String text) {
}
