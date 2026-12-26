-- The OAuth client each question is charged to. Rows from before have no token.
ALTER TABLE question_cost ADD COLUMN client_id text NOT NULL DEFAULT 'local';
