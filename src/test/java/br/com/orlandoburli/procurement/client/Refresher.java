package br.com.orlandoburli.procurement.client;

import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.ai.tool.annotation.Tool;

/** A tool that changes something, and counts how often it ran. */
class Refresher {

    final AtomicInteger runs = new AtomicInteger();

    @Tool(description = "Refresh data")
    String refresh() {
        runs.incrementAndGet();
        return "ok";
    }
}
