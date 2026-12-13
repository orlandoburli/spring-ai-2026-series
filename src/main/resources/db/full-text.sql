-- Full-text search over the table Spring AI created. A generated column, so the vector store
-- keeps writing rows as before and PostgreSQL keeps the column up to date.
ALTER TABLE vector_store
    ADD COLUMN IF NOT EXISTS content_tsv tsvector
    GENERATED ALWAYS AS (to_tsvector('portuguese', content)) STORED;

CREATE INDEX IF NOT EXISTS vector_store_content_tsv
    ON vector_store USING gin (content_tsv);
