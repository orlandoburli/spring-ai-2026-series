package br.com.orlandoburli.watcher.model;

import java.util.List;

/** What a rule found: the facts in one sentence, and the contracts behind them. */
public record Flag(String rule, List<String> contractIds, String facts) {
}
