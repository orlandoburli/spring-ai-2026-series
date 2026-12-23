package br.com.orlandoburli.procurement.component.answer;

import br.com.orlandoburli.procurement.component.guard.PersonalDataRedactor;
import br.com.orlandoburli.procurement.component.guard.TokenVault;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.model.tool.ToolCallDecisions;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import br.com.orlandoburli.procurement.dao.PendingToolCalls;
import br.com.orlandoburli.procurement.model.chat.AnswerOutcome;
import br.com.orlandoburli.procurement.model.chat.Paused;
import br.com.orlandoburli.procurement.model.chat.PendingCallView;
import br.com.orlandoburli.procurement.model.chat.PendingCalls;
import br.com.orlandoburli.procurement.model.chat.PendingDecision;
import br.com.orlandoburli.procurement.model.chat.QuestionTurn;
import br.com.orlandoburli.procurement.model.chat.RetrievedSources;
import br.com.orlandoburli.procurement.model.chat.TurnLog;

/** Keeps a conversation that waits for a decision, and describes the calls that wait. */
@Component
@Profile("!worker")
public class PauseHandler {

    private final PendingToolCalls pending;

    private final TokenVault vault;

    public PauseHandler(PendingToolCalls pending, TokenVault vault) {
        this.pending = pending;
        this.vault = vault;
    }

    AnswerOutcome pause(QuestionTurn turn, TurnLog seen, ChatResponse response, RetrievedSources sources) {
        AssistantMessage reply = response.getResults()
            .stream()
            .map(Generation::getOutput)
            .filter(AssistantMessage::hasToolCalls)
            .findFirst()
            .orElseThrow();
        Set<String> awaiting = Set.copyOf(ToolCallDecisions.awaitingDecision(response));
        String id = pending.save(new PendingCalls(turn.sessionId(), turn.question(), turn.model(), seen.prompt(),
                reply, awaiting, sources));
        vault.keep(id, turn.tokens());

        List<String> keys = ToolCallDecisions.toolCallKeys(reply);
        List<PendingCallView> calls = new ArrayList<>();
        for (int i = 0; i < keys.size(); i++) {
            if (awaiting.contains(keys.get(i))) {
                AssistantMessage.ToolCall call = reply.getToolCalls().get(i);
                calls.add(new PendingCallView(keys.get(i), call.name(), arguments(PersonalDataRedactor.mask(call.arguments(), turn.tokens()))));
            }
        }
        return new Paused(turn.sessionId(), new PendingDecision(id, calls));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> arguments(String json) {
        return JsonMapper.shared().readValue(json, Map.class);
    }
}
