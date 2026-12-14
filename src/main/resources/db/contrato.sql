-- The contracts as plain rows, for the tools: what has to be counted and summed.
CREATE EXTENSION IF NOT EXISTS unaccent;

CREATE TABLE IF NOT EXISTS contrato (
    numero_controle_pncp text PRIMARY KEY,
    orgao_cnpj           text NOT NULL,
    orgao_nome           text NOT NULL,
    uf                   text,
    municipio            text,
    fornecedor_nome      text,
    fornecedor_ni        text,
    objeto               text,
    valor_global         numeric(18,2),
    data_assinatura      date
);
CREATE INDEX IF NOT EXISTS contrato_orgao ON contrato (orgao_cnpj, data_assinatura);
CREATE INDEX IF NOT EXISTS contrato_uf    ON contrato (uf, data_assinatura);
CREATE INDEX IF NOT EXISTS contrato_fornecedor ON contrato (fornecedor_ni);

-- The publication days that were loaded, so a tool can say what it does not know.
-- An empty orgao_cnpj means every agency.
CREATE TABLE IF NOT EXISTS contrato_carga (
    orgao_cnpj text NOT NULL,
    de         date NOT NULL,
    ate        date NOT NULL,
    PRIMARY KEY (orgao_cnpj, de, ate)
);
