package br.com.orlandoburli.procurement.service;

import br.com.orlandoburli.procurement.component.guard.TokenVault;
import br.com.orlandoburli.procurement.model.guard.TokenMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import br.com.orlandoburli.procurement.component.answer.AnswerLoop;
import br.com.orlandoburli.procurement.component.answer.PausedCallExecutor;
import br.com.orlandoburli.procurement.component.chat.SessionLease;
import br.com.orlandoburli.procurement.component.chat.SessionLock;
import br.com.orlandoburli.procurement.dao.PendingToolCalls;
import br.com.orlandoburli.procurement.exception.InvalidDecisionsException;
import br.com.orlandoburli.procurement.exception.PendingNotFoundException;
import br.com.orlandoburli.procurement.model.chat.AnswerOutcome;
import br.com.orlandoburli.procurement.model.chat.Decision;
import br.com.orlandoburli.procurement.model.chat.PendingCalls;
import br.com.orlandoburli.procurement.model.chat.QuestionTurn;

/** Runs or refuses the paused calls, then lets the model finish the answer. */
@Service
@Profile("!worker")
public class DecisionService {

    private final ChatClient resume;
    private final SessionLock locks;
    private final PendingToolCalls pending;
    private final PausedCallExecutor executor;
    private final AnswerLoop loop;
    private final TokenVault vault;

    public DecisionService(@Qualifier("resumeChatClient") ChatClient resume, SessionLock locks,
            PendingToolCalls pending, PausedCallExecutor executor, AnswerLoop loop, TokenVault vault) {
        this.resume = resume;
        this.locks = locks;
        this.pending = pending;
        this.executor = executor;
        this.loop = loop;
        this.vault = vault;
    }

    public String sessionOf(String id) {
        return pending.find(id).orElseThrow(PendingNotFoundException::new).sessionId();
    }

    public AnswerOutcome decide(String id, List<Decision> decisions) {
        PendingCalls found = pending.find(id).orElseThrow(PendingNotFoundException::new);
        try (SessionLease lease = locks.acquire(found.sessionId())) {
            Set<String> decided = decisions.stream().map(Decision::key).collect(Collectors.toSet());
            if (decided.size() != decisions.size() || !decided.equals(found.awaiting())) {
                throw new InvalidDecisionsException(found.awaiting());
            }
            if (!pending.remove(id)) {
                throw new PendingNotFoundException();
            }
            TokenMap tokens = vault.of(id);
            vault.drop(id);
            List<Message> conversation = executor.execute(found, decisions, tokens);
            var turn = new QuestionTurn(found.question(), found.model(), found.sessionId(), tokens);
            return loop.run(turn, feedback -> {
                var request = resume.prompt().messages(conversation);
                if (feedback != null) {
                    request.messages(new SystemMessage(feedback));
                }
                return request;
            }, seen -> found.sources());
        }
    }
}
