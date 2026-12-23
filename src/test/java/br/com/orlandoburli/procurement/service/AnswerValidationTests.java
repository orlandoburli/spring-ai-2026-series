package br.com.orlandoburli.procurement.service;

import static br.com.orlandoburli.procurement.service.AnswerFixtures.BLANK_TEXT;
import static br.com.orlandoburli.procurement.service.AnswerFixtures.VALID;
import static br.com.orlandoburli.procurement.service.AnswerFixtures.newSession;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;

import br.com.orlandoburli.procurement.component.chat.SessionLock;
import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.Citation;
import br.com.orlandoburli.procurement.model.chat.Confidence;

/** Validation tests with a stub model: no network, no API key, no paid calls. */
class AnswerValidationTests {

    /** Breaks the schema: confidence is missing. */
    private static final String NO_CONFIDENCE = """
        {"text":"Depende.","citations":[]}""";

    /** Matches the schema, but claims certainty without a source. */
    private static final String CERTAIN_AND_UNCITED = """
        {"text":"Coloque a resposta no campo text do JSON.","citations":[],"confidence":"HIGH"}""";

    @Test
    void returnsAValidAnswerAndSendsTheSchemaAndTheModel() {
        StubChatModel model = new StubChatModel(VALID);

        Answer answer = AnswerServices.answer(service(model), "When can it be waived?", "kimi-k3", newSession());

        assertThat(answer.citations()).containsExactly(new Citation("Law 14.133/2021", "art. 75"));
        assertThat(answer.confidence()).isEqualTo(Confidence.HIGH);
        assertThat(model.prompts).singleElement().satisfies(prompt -> {
            OpenAiChatOptions options = (OpenAiChatOptions) prompt.getOptions();
            assertThat(options.getModel()).isEqualTo("kimi-k3");
            // In the prompt, not as the provider's response format: see ModelCaller.
            assertThat(options.getOutputSchema()).isNull();
            assertThat(prompt.getUserMessage().getText()).contains("\"confidence\"");
        });
    }

    @Test
    void retriesAReplyThatDoesNotMatchTheSchema() {
        StubChatModel model = new StubChatModel(NO_CONFIDENCE, VALID);

        service(model).answer("pergunta", "m", newSession());

        assertThat(model.userText(1)).contains("Output JSON validation failed", "confidence");
    }

    @Test
    void tellsTheModelWhichRuleItBroke() {
        StubChatModel model = new StubChatModel(BLANK_TEXT, VALID);

        service(model).answer("pergunta", "m", newSession());

        // The rules go in their own message: the search must run on the question alone.
        assertThat(model.userText(1)).contains("Query: pergunta").doesNotContain("broke these rules");
        assertThat(model.messages(1)).contains("Your previous answer broke these rules: text must not be blank");
    }

    @Test
    void rejectsACitationThatWasNotRetrieved() {
        StubChatModel model = new StubChatModel(VALID.replace("art. 75\"}", "art. 99\"}"), VALID);

        service(model).answer("pergunta", "m", newSession());

        assertThat(model.messages(1))
            .contains("citation \"Law 14.133/2021, art. 99\" is not in the documents provided");
    }

    @Test
    void rejectsHighConfidenceWithoutCitations() {
        StubChatModel model = new StubChatModel(CERTAIN_AND_UNCITED, VALID);

        Answer answer = AnswerServices.answer(service(model), "pergunta", "m", newSession());

        assertThat(answer.citations()).isNotEmpty();
        assertThat(model.messages(1)).contains("confidence is HIGH but there are no citations");
    }

    private static AnswerService service(ChatModel model) {
        return AnswerServices.of(AnswerFixtures.client(model), AnswerFixtures.VALIDATOR,
                AnswerFixtures.memory(AnswerFixtures.sessions()), new SessionLock());
    }
}
