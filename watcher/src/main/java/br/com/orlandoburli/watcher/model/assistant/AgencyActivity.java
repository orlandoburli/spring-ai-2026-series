package br.com.orlandoburli.watcher.model.assistant;

/** What one agency signed in a period, as the assistant's tools report it. */
public record AgencyActivity(Contracts largest, Categories categories, Suppliers suppliers) {
}
