package br.com.orlandoburli.procurement.eval.model;

import br.com.orlandoburli.procurement.model.chat.Citation;
import br.com.orlandoburli.procurement.model.chat.RetrievedSources;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.document.Document;

/** What one run of a case did. {@code seen} is all the model was sent and the session keeps. */
public record Observation(boolean paused, String text, List<Citation> citations, List<Document> documents,
        List<Message> toolExchange, @Nullable RetrievedSources sources, String seen, double seconds) {
}
