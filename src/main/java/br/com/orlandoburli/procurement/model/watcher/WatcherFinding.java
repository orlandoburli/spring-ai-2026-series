package br.com.orlandoburli.procurement.model.watcher;

import java.util.List;

public record WatcherFinding(String rule, List<String> contractIds, String explanation) {
}
