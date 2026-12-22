package br.com.orlandoburli.procurement.component.chat;

public interface SessionLease extends AutoCloseable {

    @Override
    void close();
}
