package br.com.orlandoburli.watcher.model;

import java.util.List;

/** One flag and the sentences that describe it. */
public record Finding(String rule, List<String> contractIds, String explanation) {
}
