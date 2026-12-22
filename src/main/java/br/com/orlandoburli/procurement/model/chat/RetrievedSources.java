package br.com.orlandoburli.procurement.model.chat;

import java.util.Set;

/**
 * What the model was given, and therefore what it may cite.
 *
 * @param contracts control numbers
 * @param articles the article numbers retrieved from the law
 */
public record RetrievedSources(Set<String> contracts, Set<String> articles) {
}
