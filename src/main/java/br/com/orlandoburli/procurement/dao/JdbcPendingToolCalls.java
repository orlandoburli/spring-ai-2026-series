package br.com.orlandoburli.procurement.dao;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

import br.com.orlandoburli.procurement.model.chat.PendingCalls;
import br.com.orlandoburli.procurement.model.chat.PendingRow;
import br.com.orlandoburli.procurement.model.chat.StoredConversation;

/**
 * Keeps a paused conversation for 15 minutes. It lives on the server: whoever can edit it
 * can change what the model asked to run.
 */
@Repository
@Profile("!worker")
public class JdbcPendingToolCalls implements PendingToolCalls {

    static final Duration TIME_TO_LIVE = Duration.ofMinutes(15);

    private final JdbcClient db;
    private final JsonMapper json;
    private final Clock clock;
    private volatile boolean tableExists;

    @Autowired
    public JdbcPendingToolCalls(JdbcClient db, JsonMapper json) {
        this(db, json, Clock.systemUTC());
    }

    public JdbcPendingToolCalls(JdbcClient db, JsonMapper json, Clock clock) {
        this.db = db;
        this.json = json;
        this.clock = clock;
    }

    @Override
    public String save(PendingCalls pending) {
        prepare();
        String id = UUID.randomUUID().toString();
        db.sql("INSERT INTO pending_tool_call (id, session_id, body, expires_at) VALUES (?, ?, ?, ?)")
            .params(id, pending.sessionId(), json.writeValueAsString(StoredMessages.conversation(pending)),
                    Timestamp.from(clock.instant().plus(TIME_TO_LIVE)))
            .update();
        return id;
    }

    @Override
    public Optional<PendingCalls> find(String id) {
        prepare();
        return db.sql("SELECT session_id, body FROM pending_tool_call WHERE id = ?")
            .param(id)
            .query((row, n) -> new PendingRow(row.getString("session_id"), row.getString("body")))
            .optional()
            .map(row -> {
                StoredConversation body = json.readValue(row.body(), StoredConversation.class);
                return new PendingCalls(row.sessionId(), body.question(), body.model(),
                        body.prompt().stream().map(StoredMessages::message).toList(),
                        (AssistantMessage) StoredMessages.message(body.reply()), body.awaiting(), body.sources());
            });
    }

    @Override
    public boolean remove(String id) {
        return db.sql("DELETE FROM pending_tool_call WHERE id = ?").param(id).update() == 1;
    }

    @Override
    public void removeSession(String sessionId) {
        prepare();
        db.sql("DELETE FROM pending_tool_call WHERE session_id = ?").param(sessionId).update();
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
}
