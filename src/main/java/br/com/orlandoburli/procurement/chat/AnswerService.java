package br.com.orlandoburli.procurement.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.validation.Validator;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClient.ChatClientRequestSpec;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.client.advisor.StructuredOutputValidationAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallDecision;
import org.springframework.ai.model.tool.ToolCallDecisions;
import org.springframework.ai.model.tool.ToolCallLimitExceededException;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import br.com.orlandoburli.procurement.tools.ContractTools;
import br.com.orlandoburli.procurement.tools.RefreshTools;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Asks for an {@link Answer} and checks it in two layers: the schema advisor checks the
 * shape of the JSON, and Bean Validation checks the content, including that every citation
 * points at a retrieved document or at a tool call of the turn. Each layer retries once.
 *
 * <p>The session keeps one turn per question: the question, the tool calls and results of
 * the accepted attempt and the text of the answer. A rejected attempt, or a question that
 * gets no valid answer, leaves nothing.
 */
@Service
@Profile("!worker")
class AnswerService {

    private static final Log log = LogFactory.getLog(AnswerService.class);

    private static final int MAX_ATTEMPTS = 2;

    private final ChatClient chat;
    private final ChatClient resume;
    private final Validator validator;
    private final ConversationMemory memory;
    private final SessionLock locks;
    private final PendingToolCalls pending;
    private final ToolCallingManager toolCalls;
    private final RefreshTools refresh;
    private final List<ToolCallback> allTools;

    // Added per request, not as a default advisor: it does not support streaming, and
    // /chat uses the same ChatClient. Spring AI's default is three retries.
    private final StructuredOutputValidationAdvisor schemaValidation = StructuredOutputValidationAdvisor.builder()
        .outputType(Answer.class)
        .maxRepeatAttempts(1)
        .build();

    AnswerService(ChatClient chat, @Qualifier("resumeChatClient") ChatClient resume, Validator validator,
            ConversationMemory memory, SessionLock locks, PendingToolCalls pending, ToolCallingManager toolCalls,
            ContractTools contracts, RefreshTools refresh) {
        this.chat = chat;
        this.resume = resume;
        this.validator = validator;
        this.memory = memory;
        this.locks = locks;
        this.pending = pending;
        this.toolCalls = toolCalls;
        this.refresh = refresh;
        this.allTools = List.of(ToolCallbacks.from(contracts, refresh));
    }

    /** The question a turn is about, however many requests it takes. */
    private record Turn(String question, String model, String sessionId) {
    }

    AnswerOutcome answer(String question, String model, String sessionId) {
        try (SessionLock.Lease lease = locks.acquire(sessionId)) {
            List<Message> history = memory.history(sessionId);
            return validAnswer(new Turn(question, model, sessionId), feedback -> {
                var request = chat.prompt().messages(history);
                if (feedback != null) {
                    // Sent apart from the question, so the search runs on the question alone.
                    request.messages(new SystemMessage(feedback));
                }
                return request.user(question);
            }, log -> RetrievedSources.of(log.documents));
        }
    }

    /** Runs or refuses the paused calls, then lets the model finish the answer. */
    AnswerOutcome decide(String id, List<Decision> decisions) {
        PendingCalls found = pending.find(id).orElseThrow(PendingNotFoundException::new);
        try (SessionLock.Lease lease = locks.acquire(found.sessionId())) {
            Set<String> decided = decisions.stream().map(Decision::chave).collect(Collectors.toSet());
            if (decided.size() != decisions.size() || !decided.equals(found.awaiting())) {
                throw new InvalidDecisionsException(found.awaiting());
            }
            if (!pending.remove(id)) {
                throw new PendingNotFoundException();
            }
            List<Message> conversation = execute(found, decisions);
            return validAnswer(new Turn(found.question(), found.model(), found.sessionId()), feedback -> {
                var request = resume.prompt().messages(conversation);
                if (feedback != null) {
                    request.messages(new SystemMessage(feedback));
                }
                return request;
            }, log -> found.sources());
        }
    }

    /** The conversation with the results of the paused calls. */
    private List<Message> execute(PendingCalls found, List<Decision> decisions) {
        // A call the person was not asked about, such as a read in the same reply, runs.
        List<ToolCallDecision> all = new ArrayList<>();
        for (String key : ToolCallDecisions.toolCallKeys(found.reply())) {
            all.add(decisions.stream()
                .filter(decision -> decision.chave().equals(key))
                .findFirst()
                .map(decision -> decision.permitir() ? ToolCallDecision.allow(key) : deny(key, decision.mensagem()))
                .orElseGet(() -> ToolCallDecision.allow(key)));
        }
        var options = ToolCallingChatOptions.builder().toolCallbacks(allTools).build();
        try {
            return toolCalls
                .executeToolCalls(new Prompt(found.prompt(), options),
                        new ChatResponse(List.of(new Generation(found.reply()))), new ToolCallDecisions(all))
                .conversationHistory();
        }
        catch (ToolCallLimitExceededException e) {
            throw new ToolLimitException();
        }
    }

    private static ToolCallDecision deny(String key, @Nullable String message) {
        return message == null || message.isBlank() ? ToolCallDecision.deny(key) : ToolCallDecision.deny(key, message);
    }

    private AnswerOutcome validAnswer(Turn turn, Function<@Nullable String, ChatClientRequestSpec> requests,
            Function<TurnLog, RetrievedSources> retrieved) {
        @Nullable String feedback = null;
        for (int attempt = 1; ; attempt++) {
            var seen = new TurnLog();
            @Nullable Answer answer = null;
            List<String> problems = List.of("the reply was empty");
            try {
                ResponseEntity<ChatResponse, Answer> reply = ask(requests.apply(feedback), turn, seen);
                answer = reply.entity();
                logUsage(reply.response());
            }
            catch (RuntimeException e) {
                // A paused or stopped loop has no answer to parse.
                if (!(e instanceof JacksonException) && !stopped(seen.reply)) {
                    throw e;
                }
                problems = List.of("the reply was not JSON matching the schema");
            }

            ChatResponse last = seen.reply;
            logToolCalls(seen);
            if (limitReached(last)) {
                throw new ToolLimitException();
            }
            if (last != null && !ToolCallDecisions.awaitingDecision(last).isEmpty()) {
                return pause(turn, seen, last, retrieved.apply(seen));
            }
            if (answer != null) {
                problems = violations(answer);
                if (problems.isEmpty()) {
                    problems = citationProblems(answer, retrieved.apply(seen).with(seen.toolExchange()));
                }
                if (problems.isEmpty()) {
                    memory.store(turn.sessionId(), turn.question(), seen.toolExchange(), answer.text());
                    return new AnswerOutcome.Answered(turn.sessionId(), answer);
                }
            }
            if (attempt == MAX_ATTEMPTS) {
                throw new InvalidAnswerException(problems);
            }
            feedback = "Your previous answer broke these rules: "
                + String.join("; ", problems) + ". Answer again and fix them.";
        }
    }

    private ResponseEntity<ChatResponse, Answer> ask(ChatClientRequestSpec request, Turn turn, TurnLog seen) {
        return request
            .options(ChatOptions.builder().model(turn.model()))
            // Only /answer can pause for a decision, so only it offers the refresh tool.
            .tools(refresh)
            .advisors(schemaValidation, memory.turns(), TurnRecorder.outsideTheLoop(), TurnRecorder.insideTheLoop())
            .advisors(SessionAdvisors.session(turn.sessionId()))
            .advisors(advisors -> advisors.param(TurnLog.KEY, seen))
            .call()
            // Not the provider's structured output: with tools in the request, the model behind
            // it keeps calling them and never writes the JSON. The schema goes in the prompt.
            .responseEntity(Answer.class);
    }

    private static boolean stopped(@Nullable ChatResponse response) {
        return response != null
                && (limitReached(response) || !ToolCallDecisions.awaitingDecision(response).isEmpty());
    }

    private static boolean limitReached(@Nullable ChatResponse response) {
        return response != null && response.getResults()
            .stream()
            .anyMatch(result -> ToolCallLimitExceededException.FINISH_REASON
                .equals(result.getMetadata().getFinishReason()));
    }

    private AnswerOutcome pause(Turn turn, TurnLog seen, ChatResponse response, RetrievedSources sources) {
        AssistantMessage reply = response.getResults()
            .stream()
            .map(Generation::getOutput)
            .filter(AssistantMessage::hasToolCalls)
            .findFirst()
            .orElseThrow();
        Set<String> awaiting = Set.copyOf(ToolCallDecisions.awaitingDecision(response));
        String id = pending.save(new PendingCalls(turn.sessionId(), turn.question(), turn.model(), seen.prompt,
                reply, awaiting, sources));

        List<String> keys = ToolCallDecisions.toolCallKeys(reply);
        List<AnswerOutcome.Call> calls = new ArrayList<>();
        for (int i = 0; i < keys.size(); i++) {
            if (awaiting.contains(keys.get(i))) {
                AssistantMessage.ToolCall call = reply.getToolCalls().get(i);
                calls.add(new AnswerOutcome.Call(keys.get(i), call.name(), arguments(call.arguments())));
            }
        }
        return new AnswerOutcome.Paused(turn.sessionId(), new AnswerOutcome.Pending(id, calls));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> arguments(String json) {
        return JsonMapper.shared().readValue(json, Map.class);
    }

    /** What the model asked the tools for, to follow the loop in the log. */
    private static void logToolCalls(TurnLog seen) {
        seen.toolExchange()
            .stream()
            .filter(AssistantMessage.class::isInstance)
            .flatMap(message -> ((AssistantMessage) message).getToolCalls().stream())
            .forEach(call -> log.info("tool " + call.name() + " " + call.arguments()));
    }

    private static void logUsage(@Nullable ChatResponse response) {
        if (response != null && log.isDebugEnabled()) {
            var usage = response.getMetadata().getUsage();
            log.debug("tokens: prompt " + usage.getPromptTokens() + ", completion " + usage.getCompletionTokens());
        }
    }

    /**
     * A citation of something the app did not retrieve is a broken rule like any other, and
     * so is high confidence with no source at all.
     */
    private List<String> citationProblems(Answer answer, RetrievedSources sources) {
        if (answer.confidence() == Confidence.HIGH && answer.citations().isEmpty()) {
            return List.of("confidence is HIGH but there are no citations: cite the documents used, "
                    + "or set confidence to LOW if the documents do not answer the question");
        }
        return answer.citations().stream()
            .filter(citation -> !sources.contains(citation))
            .map(citation -> "citation \"%s, %s\" is not in the documents provided"
                .formatted(citation.document(), citation.reference()))
            .toList();
    }

    private List<String> violations(Answer answer) {
        return validator.validate(answer).stream()
            .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
            .sorted()
            .toList();
    }
}
