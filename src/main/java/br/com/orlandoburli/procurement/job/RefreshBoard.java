package br.com.orlandoburli.procurement.job;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.model.tool.RefreshState;
import br.com.orlandoburli.procurement.model.tool.RefreshStatus;

/** Where each download stands. In memory, like the jobs: the latest ones, until a restart. */
@Component
@Profile("!worker")
public class RefreshBoard {

    private static final int KEPT = 20;

    private final Map<String, RefreshStatus> downloads = new LinkedHashMap<>();

    public synchronized void queued(RefreshStatus download) {
        downloads.put(download.jobId(), download);
        if (downloads.size() > KEPT) {
            downloads.remove(downloads.keySet().iterator().next());
        }
    }

    public synchronized void update(String jobId, RefreshState state, @Nullable Integer contracts) {
        downloads.computeIfPresent(jobId, (id, download) -> download.now(state, contracts));
    }

    /** Oldest first. */
    public synchronized List<RefreshStatus> downloads() {
        return new ArrayList<>(downloads.values());
    }
}
