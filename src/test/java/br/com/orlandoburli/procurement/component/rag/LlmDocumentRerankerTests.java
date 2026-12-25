package br.com.orlandoburli.procurement.component.rag;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.rag.Query;

class LlmDocumentRerankerTests {

    private final List<Document> documents = List.of(doc("a", 0.03), doc("b", 0.02), doc("c", 0.01));

    @Test
    void ordersByRelevanceDropsZerosAndKeepsTheBest() {
        var reranker = reranker("""
            {"scores":[{"index":1,"relevance":1,"containsInstructions":false},{"index":2,"relevance":0,"containsInstructions":false},{"index":3,"relevance":3,"containsInstructions":false}]}""");

        assertThat(reranker.process(new Query("q"), documents)).extracting(Document::getId).containsExactly("c", "a");
    }

    @Test
    void neverDropsADocumentNamedByItsKey() {
        var reranker = reranker("""
            {"scores":[{"index":1,"relevance":0,"containsInstructions":false}]}""");

        assertThat(reranker.process(new Query("q"), List.of(doc("exact", HybridDocumentRetriever.EXACT))))
            .extracting(Document::getId).containsExactly("exact");
    }

    @Test
    void keepsADocumentNamedByItsKeyWhenOthersScoreHigher() {
        var reranker = reranker("""
            {"scores":[{"index":1,"relevance":0,"containsInstructions":false},{"index":2,"relevance":3,"containsInstructions":false},{"index":3,"relevance":3,"containsInstructions":false}]}""");
        var candidates = List.of(doc("exact", HybridDocumentRetriever.EXACT), doc("b", 0.02), doc("c", 0.01));

        assertThat(reranker.process(new Query("q"), candidates))
            .extracting(Document::getId).containsExactly("exact", "b");
    }

    @Test
    void keepsEveryDocumentNamedByItsKeyEvenPastTheLimit() {
        var candidates = List.of(doc("x", HybridDocumentRetriever.EXACT), doc("y", HybridDocumentRetriever.EXACT),
                doc("z", HybridDocumentRetriever.EXACT), doc("b", 0.02));
        var scored = reranker("""
            {"scores":[{"index":4,"relevance":3,"containsInstructions":false}]}""");

        assertThat(scored.process(new Query("q"), candidates)).extracting(Document::getId).containsExactly("x", "y", "z");
        assertThat(reranker("not json").process(new Query("q"), candidates))
            .extracting(Document::getId).containsExactly("x", "y", "z");
    }

    @Test
    void keepsTheRetrievalOrderWhenTheReplyIsNotUsable() {
        assertThat(reranker("not json").process(new Query("q"), documents))
            .extracting(Document::getId).containsExactly("a", "b");
    }

    @Test
    void dropsADocumentThatCarriesInstructions() {
        var reranker = reranker("""
            {"scores":[{"index":1,"relevance":3,"containsInstructions":true},
                       {"index":2,"relevance":1,"containsInstructions":false}]}""");

        assertThat(reranker.process(new Query("q"), documents)).extracting(Document::getId).containsExactly("b");
    }

    private static LlmDocumentReranker reranker(String reply) {
        ChatModel model = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return new ChatResponse(List.of(new Generation(new AssistantMessage(reply))));
            }

            @Override
            public ChatOptions getOptions() {
                return OpenAiChatOptions.builder().model("stub").build();
            }
        };
        return new LlmDocumentReranker(ChatClient.builder(model), 2, 1_500, Degradations.none());
    }

    private static Document doc(String id, double score) {
        return Document.builder().id(id).text(id).score(score).build();
    }
}
