-- What the provider charged to the balance, per day (UTC).
CREATE TABLE daily_spend (
    day date PRIMARY KEY,
    usd numeric(14, 8) NOT NULL DEFAULT 0
);

-- One row per question, for the dashboard. No question or answer text.
CREATE TABLE question_cost (
    at            timestamptz NOT NULL DEFAULT now(),
    session_id    text        NOT NULL,
    trace_id      text,
    cost_usd      numeric(14, 8) NOT NULL,
    list_cost_usd numeric(14, 8) NOT NULL,
    latency_ms    bigint      NOT NULL,
    degraded      boolean     NOT NULL
);
CREATE INDEX question_cost_at ON question_cost (at);
