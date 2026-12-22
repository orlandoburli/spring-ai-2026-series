package br.com.orlandoburli.procurement.component.chat;

import java.util.concurrent.Semaphore;

public final class SessionLockEntry {

    final Semaphore permit = new Semaphore(1, true);

    // Read and written only inside the map's compute methods.
    int users;
}
