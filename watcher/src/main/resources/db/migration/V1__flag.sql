-- What the watcher flagged. Its own schema: it never reads the assistant's tables.
CREATE TABLE flag (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    flagged_at   timestamptz NOT NULL DEFAULT now(),
    agency_cnpj  text NOT NULL,
    period_from  date NOT NULL,
    period_to    date NOT NULL,
    rule         text NOT NULL,
    contract_ids text[] NOT NULL,
    explanation  text NOT NULL,
    UNIQUE (agency_cnpj, period_from, period_to, rule, contract_ids)
);
