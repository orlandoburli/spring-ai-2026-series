package br.com.orlandoburli.procurement.component.answer;

import java.util.Map;
import org.springframework.ai.tool.ToolCallback;
import br.com.orlandoburli.procurement.component.guard.GuardedTools;
import br.com.orlandoburli.procurement.model.guard.TokenMap;
import org.springframework.ai.chat.client.ChatClient.ChatClientRequestSpec;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.client.advisor.StructuredOutputValidationAdvisor;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.component.chat.TurnRecorder;
import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.QuestionTurn;
import br.com.orlandoburli.procurement.model.chat.TurnLog;
import br.com.orlandoburli.procurement.tool.RefreshTools;

/** One call to the model for a structured answer, with its advisors. */
@Component
@Profile("!worker")
public class AnswerRequest {

    private final ConversationMemory memory;
    private final ToolCallback[] refresh;

    // Added per request, not as a default advisor: it does not support streaming, and
    // /chat uses the same ChatClient. Spring AI's default is three retries.
    private final StructuredOutputValidationAdvisor schemaValidation = StructuredOutputValidationAdvisor.builder()
        .outputType(Answer.class)
        .maxRepeatAttempts(1)
        .build();

    public AnswerRequest(ConversationMemory memory, RefreshTools refresh, GuardedTools guarded) {
        this.memory = memory;
        this.refresh = guarded.wrap(refresh);
    }

    ResponseEntity<ChatResponse, Answer> ask(ChatClientRequestSpec request, QuestionTurn turn, TurnLog seen) {
        return request
            .options(ChatOptions.builder().model(turn.model()))
            // Only /answer can pause for a decision, so only it offers the refresh tool.
            .tools((Object[]) refresh)
            .toolContext(Map.of(TokenMap.KEY, turn.tokens()))
            .advisors(advisors -> advisors.param(TokenMap.KEY, turn.tokens()))
            .advisors(schemaValidation, memory.turns(), TurnRecorder.outsideTheLoop(), TurnRecorder.insideTheLoop())
            .advisors(SessionAdvisors.session(turn.sessionId()))
            .advisors(advisors -> advisors.param(TurnLog.KEY, seen))
            .call()
            // Not the provider's structured output: with tools in the request, the model behind
            // it keeps calling them and never writes the JSON. The schema goes in the prompt.
            .responseEntity(Answer.class);
    }
}
