package br.com.orlandoburli.procurement.model.chat;

import java.util.Map;
import java.util.Set;

/**
 * What the model was given, and therefore what it may cite.
 *
 * @param contracts control numbers
 * @param norms the articles retrieved of each norm, by the norm's number, such as 14.133/2021
 */
public record RetrievedSources(Set<String> contracts, Map<String, Set<String>> norms) {
}
