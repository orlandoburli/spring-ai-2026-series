package br.com.orlandoburli.procurement.eval.run;

import br.com.orlandoburli.procurement.component.answer.DocumentSources;
import br.com.orlandoburli.procurement.component.answer.ToolSources;
import br.com.orlandoburli.procurement.model.chat.RetrievedSources;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.jspecify.annotations.Nullable;
import org.mockito.Mockito;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;

/** Listens to the spied beans: what reached the prompt on this thread, and the tokens of the run. */
public final class TurnCapture {

    private final ThreadLocal<Turn> turn = ThreadLocal.withInitial(Turn::new);
    private final AtomicLong tokens = new AtomicLong();

    public static TurnCapture listen(ChatModel model, DocumentSources documents, ToolSources tools) {
        var capture = new TurnCapture();
        Mockito.doAnswer(call -> {
            capture.turn.get().documents = call.getArgument(0);
            return call.callRealMethod();
        }).when(documents).of(Mockito.any());
        Mockito.doAnswer(call -> {
            capture.turn.get().exchange = call.getArgument(1);
            return capture.turn.get().sources = (RetrievedSources) call.callRealMethod();
        }).when(tools).add(Mockito.any(), Mockito.any());
        Mockito.doAnswer(call -> {
            var response = (ChatResponse) call.callRealMethod();
            capture.tokens.addAndGet(response.getMetadata().getUsage().getTotalTokens());
            return response;
        }).when(model).call(Mockito.any(Prompt.class));
        return capture;
    }

    void start() {
        turn.set(new Turn());
    }

    Turn current() {
        return turn.get();
    }

    public long tokens() {
        return tokens.get();
    }

    static final class Turn {
        List<Document> documents = List.of();
        List<Message> exchange = List.of();
        @Nullable RetrievedSources sources;
    }
}
