package br.com.orlandoburli.procurement.service;

import java.util.List;
import java.util.Map;
import org.springframework.ai.chat.messages.Message;
import br.com.orlandoburli.procurement.component.guard.InputGuard;
import br.com.orlandoburli.procurement.component.guard.StreamCleaner;
import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.guard.ScreenedQuestion;
import br.com.orlandoburli.procurement.model.guard.TokenMap;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import br.com.orlandoburli.procurement.component.answer.OutputCheck;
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
    private final InputGuard guard;
    private final OutputCheck output;

    public ChatStreamService(ChatClient chat, ConversationMemory memory, SessionLock locks, InputGuard guard,
            OutputCheck output) {
        this.chat = chat;
        this.memory = memory;
        this.locks = locks;
        this.guard = guard;
        this.output = output;
    }

    public Flux<String> stream(String question, String model, String sessionId) {
        // Held from the first read of the history until the stream ends, fails or is cancelled.
        return Flux.using(() -> locks.acquire(sessionId), lease -> reply(question, model, sessionId),
                SessionLease::close);
    }

    private Flux<String> reply(String question, String model, String sessionId) {
        return Flux.defer(() -> {
            List<Message> history = memory.history(sessionId);
            ScreenedQuestion screened = guard.screen(question, history);
            Answer refusal = screened.refusal();
            return refusal != null ? Flux.just(refusal.text()) : answer(screened, history, model, sessionId);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /** A failed or cancelled stream leaves nothing in the session. */
    private Flux<String> answer(ScreenedQuestion screened, List<Message> history, String model, String sessionId) {
        var text = new StringBuilder();
        TokenMap tokens = screened.tokens();
        Mono<String> store = Mono.<String>fromRunnable(() -> {
            if (!text.toString().isBlank()) {
                memory.store(sessionId, screened.question(), text.toString(), tokens);
            }
        }).subscribeOn(Schedulers.boundedElastic());
        Flux<String> chunks = chat.prompt()
            .messages(history)
            .user(user -> user.text("{question}").param("question", screened.question()))
            .options(ChatOptions.builder().model(model))
            .toolContext(Map.of(TokenMap.KEY, tokens))
            .advisors(advisors -> advisors.param(TokenMap.KEY, tokens))
            .advisors(memory.turns())
            // Not for the history, which is read above: tool search indexes the tools by it.
            .advisors(SessionAdvisors.session(sessionId))
            .stream()
            .content();
        return StreamCleaner.clean(chunks, chunk -> output.clean(chunk, tokens)).doOnNext(text::append).concatWith(store);
    }
}
