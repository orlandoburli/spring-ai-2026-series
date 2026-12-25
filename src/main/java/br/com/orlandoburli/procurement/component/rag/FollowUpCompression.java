package br.com.orlandoburli.procurement.component.rag;

import br.com.orlandoburli.procurement.model.cost.Stage;
import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;

/**
 * Turns a follow-up such as "E para obras?" into a question the search can use, with the
 * last turns of the conversation. A first question is left alone and costs no model call.
 *
 * <p>The advisor gives the post-processors the question as typed, so the standalone one
 * also goes in the query context, where the reranker reads it.
 */
public class FollowUpCompression implements QueryTransformer {

    /** Context key of the standalone question. */
    public static final String STANDALONE_QUESTION = "standaloneQuestion";

    private static final Log log = LogFactory.getLog(FollowUpCompression.class);

    private static final int TURNS = 3;

    private final QueryTransformer compression;
    private final DegradationPolicy degradation;

    public FollowUpCompression(QueryTransformer compression, DegradationPolicy degradation) {
        this.compression = compression;
        this.degradation = degradation;
    }

    @Override
    public Query transform(Query query) {
        List<Message> earlier = earlierTurns(query.history());
        if (earlier.isEmpty()) {
            return query;
        }
        return degradation.orElse(Stage.COMPRESSION, () -> standalone(query, earlier), () -> query);
    }

    private Query standalone(Query query, List<Message> earlier) {
        Query standalone = compression.transform(query.mutate().history(earlier).build());
        log.debug("standalone question: " + standalone.text());
        // The context map is the advisor's own, shared with the question as typed.
        query.context().put(STANDALONE_QUESTION, standalone.text());
        return standalone;
    }

    /**
     * The history the advisor gives is the whole prompt: the system message, the earlier
     * turns and the current question. This keeps the last few earlier turns.
     */
    private static List<Message> earlierTurns(List<Message> history) {
        List<Message> conversation = history.stream()
            .filter(message -> message.getMessageType() == MessageType.USER
                    || message.getMessageType() == MessageType.ASSISTANT)
            // A reply that only asks for tools says nothing about the subject.
            .filter(message -> !(message instanceof AssistantMessage reply && reply.hasToolCalls()))
            .toList();
        int end = conversation.size() - 1;
        while (end >= 0 && conversation.get(end).getMessageType() != MessageType.USER) {
            end--;
        }
        int start = Math.max(end, 0);
        for (int turns = 0; start > 0 && turns < TURNS; ) {
            start--;
            if (conversation.get(start).getMessageType() == MessageType.USER) {
                turns++;
            }
        }
        return conversation.subList(start, Math.max(end, 0));
    }
}
