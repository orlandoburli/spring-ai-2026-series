package br.com.orlandoburli.watcher.component;

import java.util.List;

import br.com.orlandoburli.watcher.model.Flag;
import br.com.orlandoburli.watcher.model.assistant.AgencyActivity;

/** One thing worth a second look. A new rule is a new bean. */
public interface FlagRule {

    List<Flag> apply(AgencyActivity activity);
}
