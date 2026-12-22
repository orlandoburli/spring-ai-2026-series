package br.com.orlandoburli.procurement.model.chat;

import java.util.Map;
import java.util.Set;

/**
 * What the model was given, and therefore what it may cite: the retrieved documents and
 * the tool calls of the turn.
 *
 * @param contracts control numbers, retrieved or returned by a tool
 * @param norms the articles retrieved of each norm, by the norm's number, such as 14.133/2021
 * @param toolCalls the calls that ran and returned data
 */
public record RetrievedSources(Set<String> contracts, Map<String, Set<String>> norms, Set<ToolCallRef> toolCalls) {
}
