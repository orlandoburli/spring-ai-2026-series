package br.com.orlandoburli.procurement.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.component.chat.SessionLease;
import br.com.orlandoburli.procurement.component.chat.SessionLock;

/** A streamed answer that stores its turn only when the stream completes. */
@Service
@Profile("!worker")
public class ChatStreamService {

    private final ChatClient chat;
    private final ConversationMemory memory;
    private final SessionLock locks;

    public ChatStreamService(ChatClient chat, ConversationMemory memory, SessionLock locks) {
        this.chat = chat;
        this.memory = memory;
        this.locks = locks;
    }

    public Flux<String> stream(String question, String model, String sessionId) {
        // Held from the first read of the history until the stream ends, fails or is cancelled.
        return Flux.using(() -> locks.acquire(sessionId), lease -> reply(question, model, sessionId),
                SessionLease::close);
    }

    /** A failed or cancelled stream leaves nothing in the session. */
    private Flux<String> reply(String question, String model, String sessionId) {
        return Flux.defer(() -> {
            var text = new StringBuilder();
            Mono<String> store = Mono.<String>fromRunnable(() -> {
                if (!text.toString().isBlank()) {
                    memory.store(sessionId, question, text.toString());
                }
            }).subscribeOn(Schedulers.boundedElastic());
            return chat.prompt()
                .messages(memory.history(sessionId))
                .user(question)
                .options(ChatOptions.builder().model(model))
                .advisors(memory.turns())
                // Not for the history, which is read above: tool search indexes the tools by it.
                .advisors(SessionAdvisors.session(sessionId))
                .stream()
                .content()
                .doOnNext(text::append)
                .concatWith(store);
        });
    }
}
