package br.com.orlandoburli.procurement.chat;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;

import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * One request at a time per session, so two turns do not read the same history and
 * interleave their messages.
 *
 * <p>The lock is in memory, so it covers one instance of the app. A PostgreSQL advisory
 * lock would hold a pooled connection for the whole model call, which can take minutes.
 * With several instances, route a session to one of them or use a lease in the database.
 */
@Component
@Profile("!worker")
class SessionLock {

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();

    /** Waits for the session to be free. Close the lease once, from any thread. */
    Lease acquire(String sessionId) {
        Entry entry = entries.compute(sessionId, (id, current) -> {
            Entry used = current == null ? new Entry() : current;
            used.users++;
            return used;
        });
        // A semaphore, not a lock: a stream ends on a thread other than the one that started it.
        entry.permit.acquireUninterruptibly();
        return () -> {
            entry.permit.release();
            entries.computeIfPresent(sessionId, (id, current) -> release(current));
        };
    }

    /** Sessions with a request running or waiting. */
    int size() {
        return entries.size();
    }

    private static @Nullable Entry release(Entry entry) {
        return --entry.users == 0 ? null : entry;
    }

    interface Lease extends AutoCloseable {

        @Override
        void close();
    }

    private static final class Entry {

        private final Semaphore permit = new Semaphore(1, true);

        // Read and written only inside the map's compute methods.
        private int users;
    }
}
