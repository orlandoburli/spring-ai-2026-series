package br.com.orlandoburli.procurement.component.rag;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;

/** When a follow-up is compressed, with a stand-in for the model call. */
class FollowUpCompressionTests {

    private final List<Query> calls = new ArrayList<>();
    private final FollowUpCompression compression = new FollowUpCompression(query -> {
        calls.add(query);
        return query.mutate().text("What is the waiver limit for public works?").build();
    }, Degradations.none());

    @Test
    void leavesAFirstQuestionAlone() {
        Query query = Query.builder()
            .text("What is the limit?")
            .history(new SystemMessage("system"), new UserMessage("What is the limit?"))
            .build();

        assertThat(compression.transform(query)).isSameAs(query);
        assertThat(calls).isEmpty();
    }

    @Test
    void usesOnlyTheLastThreeEarlierTurns() {
        List<Message> history = new ArrayList<>();
        history.add(new SystemMessage("system"));
        for (int turn = 1; turn <= 5; turn++) {
            history.add(new UserMessage("q" + turn));
            history.add(new AssistantMessage("a" + turn));
        }
        history.add(new UserMessage("E para obras?"));

        compression.transform(Query.builder().text("E para obras?").history(history).build());

        assertThat(calls).singleElement().satisfies(call -> assertThat(call.history())
            .extracting(Message::getText)
            .containsExactly("q3", "a3", "q4", "a4", "q5", "a5"));
    }

    @Test
    void keepsTheQuestionWhenTheModelFails() {
        QueryTransformer failing = new FollowUpCompression(query -> {
            throw new IllegalStateException("no balance");
        }, Degradations.none());
        Query query = Query.builder()
            .text("E para obras?")
            .history(new UserMessage("q"), new AssistantMessage("a"), new UserMessage("E para obras?"))
            .build();

        assertThat(failing.transform(query)).isSameAs(query);
    }

    /** The advisor gives the post-processors the question as typed: the context carries the other one. */
    @Test
    void thePostProcessorsFindTheStandaloneQuestion() {
        AtomicReference<Query> seen = new AtomicReference<>();
        RetrievalAugmentationAdvisor advisor = RetrievalAugmentationAdvisor.builder()
            .queryTransformers(compression)
            .documentRetriever(query -> List.of())
            .documentPostProcessors((query, documents) -> {
                seen.set(query);
                return documents;
            })
            .build();
        ChatModel model = prompt -> new ChatResponse(List.of(new Generation(new AssistantMessage("ok"))));

        ChatClient.builder(model).defaultAdvisors(advisor).build()
            .prompt()
            .messages(new UserMessage("q"), new AssistantMessage("a"))
            .user("E para obras?")
            .call()
            .content();

        assertThat(seen.get().text()).isEqualTo("E para obras?");
        assertThat(seen.get().context())
            .containsEntry(FollowUpCompression.STANDALONE_QUESTION, "What is the waiver limit for public works?");
    }
}
