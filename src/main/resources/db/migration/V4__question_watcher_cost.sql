-- The part of a question's list price that the contract watcher spent, so a delegated
-- question can be read hop by hop.
ALTER TABLE question_cost ADD COLUMN watcher_list_cost_usd numeric(14, 8) NOT NULL DEFAULT 0;
