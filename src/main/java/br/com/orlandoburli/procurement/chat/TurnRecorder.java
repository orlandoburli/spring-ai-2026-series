package br.com.orlandoburli.procurement.chat;

import java.util.List;
import java.util.function.BiConsumer;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;

/** Writes into the call's {@link TurnLog}, from one side or the other of the tool loop. */
record TurnRecorder(String name, int order, BiConsumer<TurnLog, Exchange> write) implements CallAdvisor {

    record Exchange(ChatClientRequest request, ChatClientResponse response) {
    }

    /** Outside the loop: the final reply, and what was retrieved. */
    static TurnRecorder outsideTheLoop() {
        return new TurnRecorder("turnReply", ToolCallingAdvisor.DEFAULT_ORDER - 40, (log, exchange) -> {
            log.reply = exchange.response().chatResponse();
            if (exchange.response().context().get(RetrievalAugmentationAdvisor.DOCUMENT_CONTEXT) instanceof List<?> l) {
                log.documents = l.stream().map(Document.class::cast).toList();
            }
        });
    }

    /** Inside the loop: each request to the model, which holds the tool results so far. */
    static TurnRecorder insideTheLoop() {
        return new TurnRecorder("turnPrompt", ToolCallingAdvisor.DEFAULT_ORDER + 10,
                (log, exchange) -> log.prompt = List.copyOf(exchange.request().prompt().getInstructions()));
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        ChatClientResponse response = chain.nextCall(request);
        if (request.context().get(TurnLog.KEY) instanceof TurnLog log) {
            write.accept(log, new Exchange(request, response));
        }
        return response;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public int getOrder() {
        return order;
    }
}
