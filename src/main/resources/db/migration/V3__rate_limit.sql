-- Bucket4j keeps one token bucket per row, shared by every instance of the app.
CREATE TABLE rate_limit_bucket (
    id         text PRIMARY KEY,
    state      bytea,
    expires_at bigint
);
