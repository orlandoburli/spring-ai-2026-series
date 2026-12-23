-- The contracts as plain rows, for the tools: what has to be counted and summed.
CREATE EXTENSION IF NOT EXISTS unaccent;

CREATE TABLE IF NOT EXISTS contract (
    control_number  text PRIMARY KEY,
    agency_cnpj     text NOT NULL,
    agency_name     text NOT NULL,
    state           text,
    city            text,
    supplier_name   text,
    supplier_tax_id text,
    subject         text,
    total_value     numeric(18,2),
    signed_on       date,
    category        text
);
-- Tables created before the category was kept.
ALTER TABLE contract ADD COLUMN IF NOT EXISTS category text;
CREATE INDEX IF NOT EXISTS contract_agency ON contract (agency_cnpj, signed_on);
CREATE INDEX IF NOT EXISTS contract_state ON contract (state, signed_on);
CREATE INDEX IF NOT EXISTS contract_supplier ON contract (supplier_tax_id);

-- The publication days that were loaded, so a tool can say what it does not know.
-- An empty agency_cnpj means every agency.
CREATE TABLE IF NOT EXISTS contract_load (
    agency_cnpj     text NOT NULL,
    from_day        date NOT NULL,
    to_day          date NOT NULL,
    PRIMARY KEY (agency_cnpj, from_day, to_day)
);
