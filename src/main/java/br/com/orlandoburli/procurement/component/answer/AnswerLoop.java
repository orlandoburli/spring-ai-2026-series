package br.com.orlandoburli.procurement.component.answer;

import java.util.List;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient.ChatClientRequestSpec;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.model.tool.ToolCallDecisions;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;

import br.com.orlandoburli.procurement.component.chat.ConversationMemory;
import br.com.orlandoburli.procurement.exception.InvalidAnswerException;
import br.com.orlandoburli.procurement.exception.ToolLimitException;
import br.com.orlandoburli.procurement.model.chat.Answer;
import br.com.orlandoburli.procurement.model.chat.AnswerOutcome;
import br.com.orlandoburli.procurement.model.chat.Answered;
import br.com.orlandoburli.procurement.model.chat.QuestionTurn;
import br.com.orlandoburli.procurement.model.chat.RetrievedSources;
import br.com.orlandoburli.procurement.model.chat.TurnLog;

/**
 * Asks for an answer until it passes the checks, at most twice. The session keeps one turn
 * per question, so a rejected attempt, or a question without a valid answer, leaves nothing.
 */
@Component
@Profile("!worker")
public class AnswerLoop {

    private static final int MAX_ATTEMPTS = 2;

    private final ModelCaller model;
    private final AnswerChecker checker;
    private final ToolLoopInspector inspector;
    private final PauseHandler pauses;
    private final ToolSources toolSources;
    private final ConversationMemory memory;
    private final EarlierToolCitations earlier;
    private final OutputCheck output;

    public AnswerLoop(ModelCaller model, AnswerChecker checker, ToolLoopInspector inspector, PauseHandler pauses,
            ToolSources toolSources, ConversationMemory memory, EarlierToolCitations earlier, OutputCheck output) {
        this.model = model;
        this.checker = checker;
        this.inspector = inspector;
        this.pauses = pauses;
        this.toolSources = toolSources;
        this.memory = memory;
        this.earlier = earlier;
        this.output = output;
    }

    public AnswerOutcome run(QuestionTurn turn, Function<@Nullable String, ChatClientRequestSpec> requests,
            Function<TurnLog, RetrievedSources> retrieved) {
        @Nullable String feedback = null;
        for (int attempt = 1; ; attempt++) {
            var seen = new TurnLog();
            @Nullable Answer answer = ask(requests.apply(feedback), turn, seen);
            ChatResponse last = seen.reply();
            inspector.logToolCalls(seen);
            if (inspector.limitReached(last)) {
                throw new ToolLimitException();
            }
            if (last != null && !ToolCallDecisions.awaitingDecision(last).isEmpty()) {
                return pauses.pause(turn, seen, last, retrieved.apply(seen));
            }
            List<String> problems = answer == null
                ? List.of("the reply was not JSON matching the schema")
                : checker.problems(answer, () -> toolSources.add(retrieved.apply(seen), seen.toolExchange()));
            if (answer != null && !problems.isEmpty() && attempt == MAX_ATTEMPTS) {
                RetrievedSources sources = toolSources.add(retrieved.apply(seen), seen.toolExchange());
                answer = earlier.remove(answer, sources, seen.prompt());
                problems = checker.problems(answer, () -> sources);
            }
            if (answer != null && problems.isEmpty()) {
                problems = output.problems(answer);
            }
            if (answer != null && problems.isEmpty()) {
                Answer clean = output.clean(answer, turn.tokens());
                memory.store(turn.sessionId(), turn.question(), seen.toolExchange(), clean.text(), turn.tokens());
                return new Answered(turn.sessionId(), clean);
            }
            if (attempt == MAX_ATTEMPTS) {
                throw new InvalidAnswerException(problems);
            }
            feedback = "Your previous answer broke these rules: "
                + String.join("; ", problems) + ". Answer again and fix them.";
        }
    }

    /** Null when the reply is empty, or is not an answer because the tool loop stopped. */
    private @Nullable Answer ask(ChatClientRequestSpec request, QuestionTurn turn, TurnLog seen) {
        try {
            ResponseEntity<ChatResponse, Answer> reply = model.ask(request, turn, seen);
            inspector.logUsage(reply.response());
            return reply.entity();
        }
        catch (RuntimeException e) {
            // A paused or stopped loop has no answer to parse.
            if (!(e instanceof JacksonException) && !inspector.stopped(seen.reply())) {
                throw e;
            }
            return null;
        }
    }
}
