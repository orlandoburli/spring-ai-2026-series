package br.com.orlandoburli.procurement.ingest;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Each contract as a row of {@code contrato}, beside its document in the vector store. */
@Component
@Profile("!worker")
class ContractRows {

    /** What numeric(18,2) holds. PNCP has typing mistakes larger than this. */
    private static final BigDecimal LIMIT = BigDecimal.ONE.movePointRight(16);

    private static final String UPSERT = """
        INSERT INTO contrato (numero_controle_pncp, orgao_cnpj, orgao_nome, uf, municipio,
                              fornecedor_nome, fornecedor_ni, objeto, valor_global, data_assinatura)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT (numero_controle_pncp) DO UPDATE SET
            orgao_cnpj = excluded.orgao_cnpj, orgao_nome = excluded.orgao_nome, uf = excluded.uf,
            municipio = excluded.municipio, fornecedor_nome = excluded.fornecedor_nome,
            fornecedor_ni = excluded.fornecedor_ni, objeto = excluded.objeto,
            valor_global = excluded.valor_global, data_assinatura = excluded.data_assinatura""";

    private final JdbcTemplate db;

    ContractRows(JdbcTemplate db) {
        this.db = db;
    }

    void upsert(List<PncpContract> contracts) {
        db.batchUpdate(UPSERT, contracts, 1_000, (statement, c) -> {
            var unit = c.unidadeOrgao();
            BigDecimal value = c.valorGlobal();
            LocalDate signed = c.dataAssinatura();
            statement.setString(1, c.numeroControlePNCP());
            statement.setString(2, c.orgaoEntidade().cnpj());
            statement.setString(3, c.orgaoEntidade().razaoSocial());
            statement.setString(4, unit == null ? null : unit.ufSigla());
            statement.setString(5, unit == null ? null : unit.municipioNome());
            statement.setString(6, c.nomeRazaoSocialFornecedor());
            statement.setString(7, c.niFornecedor());
            statement.setString(8, c.objetoContrato());
            statement.setBigDecimal(9, value == null || value.abs().compareTo(LIMIT) >= 0 ? null : value);
            statement.setDate(10, signed == null ? null : Date.valueOf(signed));
        });
    }

    /** Records that the contracts published from {@code de} to {@code ate} are in the table. */
    void loaded(@Nullable String orgaoCnpj, LocalDate de, LocalDate ate) {
        db.update("INSERT INTO contrato_carga (orgao_cnpj, de, ate) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                orgaoCnpj == null ? "" : orgaoCnpj, Date.valueOf(de), Date.valueOf(ate));
    }
}
