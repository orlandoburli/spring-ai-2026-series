package br.com.orlandoburli.procurement.model.watcher;

import java.util.List;

/** The data part of the watcher's A2A artifact. */
public record WatcherReport(String agency, String cnpj, String from, String to, List<WatcherFinding> findings,
        WatcherCost cost) {
}
