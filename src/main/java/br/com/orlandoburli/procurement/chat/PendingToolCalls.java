package br.com.orlandoburli.procurement.chat;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps a paused conversation for 15 minutes. It lives on the server: whoever can edit it
 * can change what the model asked to run.
 */
@Component
@Profile("!worker")
class PendingToolCalls {

    static final Duration TIME_TO_LIVE = Duration.ofMinutes(15);

    /** A message as JSON: Spring AI's message classes are not made to be read back. */
    record Stored(String role, @Nullable String text, List<AssistantMessage.ToolCall> calls,
            List<ToolResponseMessage.ToolResponse> results) {
    }

    record Document(String question, String model, List<Stored> prompt, Stored reply, Set<String> awaiting,
            RetrievedSources sources) {
    }

    private record Row(String sessionId, String body) {
    }

    private final JdbcClient db;
    private final JsonMapper json;
    private final Clock clock;
    private volatile boolean tableExists;

    @Autowired
    PendingToolCalls(JdbcClient db, JsonMapper json) {
        this(db, json, Clock.systemUTC());
    }

    PendingToolCalls(JdbcClient db, JsonMapper json, Clock clock) {
        this.db = db;
        this.json = json;
        this.clock = clock;
    }

    String save(PendingCalls pending) {
        prepare();
        var body = new Document(pending.question(), pending.model(),
                pending.prompt().stream().map(PendingToolCalls::stored).toList(), stored(pending.reply()),
                pending.awaiting(), pending.sources());
        String id = UUID.randomUUID().toString();
        db.sql("INSERT INTO pending_tool_call (id, session_id, body, expires_at) VALUES (?, ?, ?, ?)")
            .params(id, pending.sessionId(), json.writeValueAsString(body),
                    Timestamp.from(clock.instant().plus(TIME_TO_LIVE)))
            .update();
        return id;
    }

    /** The paused conversation, unless it was already decided or has expired. */
    Optional<PendingCalls> find(String id) {
        prepare();
        return db.sql("SELECT session_id, body FROM pending_tool_call WHERE id = ?")
            .param(id)
            .query((row, n) -> new Row(row.getString("session_id"), row.getString("body")))
            .optional()
            .map(row -> {
                Document body = json.readValue(row.body(), Document.class);
                return new PendingCalls(row.sessionId(), body.question(), body.model(),
                        body.prompt().stream().map(PendingToolCalls::message).toList(),
                        (AssistantMessage) message(body.reply()), body.awaiting(), body.sources());
            });
    }

    /** True for the one caller that removed it, so a call cannot run twice. */
    boolean remove(String id) {
        return db.sql("DELETE FROM pending_tool_call WHERE id = ?").param(id).update() == 1;
    }

    /** Creates the table on first use and drops what has expired. */
    private void prepare() {
        if (!tableExists) {
            db.sql("""
                CREATE TABLE IF NOT EXISTS pending_tool_call (
                    id         text PRIMARY KEY,
                    session_id text NOT NULL,
                    body       text NOT NULL,
                    expires_at timestamptz NOT NULL
                )""").update();
            tableExists = true;
        }
        db.sql("DELETE FROM pending_tool_call WHERE expires_at <= ?")
            .param(Timestamp.from(clock.instant()))
            .update();
    }

    private static Stored stored(Message message) {
        List<AssistantMessage.ToolCall> calls = message instanceof AssistantMessage a ? a.getToolCalls() : List.of();
        List<ToolResponseMessage.ToolResponse> results = message instanceof ToolResponseMessage t
            ? t.getResponses() : List.of();
        return new Stored(message.getMessageType().getValue(), message.getText(), calls, results);
    }

    private static Message message(Stored stored) {
        String text = stored.text() == null ? "" : stored.text();
        return switch (stored.role()) {
            case "system" -> new SystemMessage(text);
            case "user" -> new UserMessage(text);
            case "assistant" -> AssistantMessage.builder().content(text).toolCalls(stored.calls()).build();
            case "tool" -> ToolResponseMessage.builder().responses(stored.results()).build();
            default -> throw new IllegalStateException("Unknown role " + stored.role());
        };
    }
}
