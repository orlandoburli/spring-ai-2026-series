package br.com.orlandoburli.procurement.tools;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * The read-only tools over the {@code contrato} table. Each one is a parameterized query:
 * nothing the model sends is concatenated into SQL.
 */
@Component
@Profile("!worker")
public class ContractTools {

    private static final int MAX_AGENCIES = 5;
    private static final int MAX_CONTRACTS = 10;
    private static final int MAX_SUPPLIERS = 10;
    private static final int MAX_OBJECT_CHARS = 200;

    /** Words of an agency's name that do not tell one agency from another. */
    private static final Set<String> FILLER = Set.of("de", "do", "da", "dos", "das", "e", "municipal");

    record AgencyQuery(String nome, @Nullable String uf) {
    }

    record Agency(String cnpj, String nome, @Nullable String uf, long contratos) {
    }

    record Agencies(List<Agency> orgaos) implements ToolResult {
    }

    record Period(String orgaoCnpj, LocalDate de, LocalDate ate) {
    }

    record Totals(long contratos, BigDecimal valorTotal, @Nullable BigDecimal valorMediano,
            @Nullable LocalDate primeiraAssinatura, @Nullable LocalDate ultimaAssinatura,
            List<String> publicacoesCarregadas) implements ToolResult {
    }

    record ContractSummary(String numeroControlePNCP, @Nullable String fornecedor, @Nullable String fornecedorNi,
            @Nullable String objeto, @Nullable BigDecimal valorGlobal, @Nullable LocalDate dataAssinatura) {
    }

    record Contracts(List<ContractSummary> contratos, List<String> publicacoesCarregadas) implements ToolResult {
    }

    record SupplierTotal(String ni, @Nullable String nome, long contratos, BigDecimal valorTotal) {
    }

    record Suppliers(List<SupplierTotal> fornecedores, List<String> publicacoesCarregadas) implements ToolResult {
    }

    record Supplier(String ni, @Nullable String nome, long contratos, BigDecimal valorTotal, long orgaos,
            List<String> maioresOrgaos) {
    }

    record SupplierComparison(Supplier a, Supplier b, List<String> publicacoesCarregadas) implements ToolResult {
    }

    private final JdbcClient db;

    ContractTools(JdbcClient db) {
        this.db = db;
    }

    @Tool(description = """
        Find public agencies by name. Use it before any other tool when the user names an
        agency instead of giving its CNPJ. Returns at most 5 candidates.""")
    ToolResult buscarOrgaos(AgencyQuery query) {
        List<String> words = new ArrayList<>(Arrays.stream(plain(query.nome()).split("[^a-z0-9]+"))
            .filter(word -> !word.isEmpty() && !FILLER.contains(word))
            .limit(8)
            .toList());
        // A city hall is registered as "MUNICIPIO DE X" or as "PREFEITURA MUNICIPAL DE X".
        boolean cityHall = words.remove("prefeitura");
        if (words.isEmpty()) {
            return new ToolError("give part of the agency's name");
        }

        var where = new StringBuilder("true");
        Map<String, Object> params = new HashMap<>();
        for (int i = 0; i < words.size(); i++) {
            where.append(" AND unaccent(lower(orgao_nome)) LIKE :w").append(i);
            params.put("w" + i, "%" + words.get(i) + "%");
        }
        if (cityHall) {
            where.append(" AND (unaccent(lower(orgao_nome)) LIKE '%prefeitura%'"
                    + " OR unaccent(lower(orgao_nome)) LIKE '%municipio%')");
        }
        String uf = query.uf();
        if (uf != null && !uf.isBlank()) {
            where.append(" AND uf = :uf");
            params.put("uf", uf.strip().toUpperCase(Locale.ROOT));
        }
        return new Agencies(db.sql("""
                SELECT orgao_cnpj, max(orgao_nome) AS nome,
                       mode() WITHIN GROUP (ORDER BY uf) AS uf, count(*) AS contratos
                FROM contrato
                WHERE %s
                GROUP BY orgao_cnpj
                ORDER BY contratos DESC, orgao_cnpj
                LIMIT %d""".formatted(where, MAX_AGENCIES))
            .params(params)
            .query((row, n) -> new Agency(row.getString("orgao_cnpj"), row.getString("nome"), row.getString("uf"),
                    row.getLong("contratos")))
            .list());
    }

    @Tool(description = """
        Count the contracts an agency signed in a period and sum their values.
        Use it for questions about how many contracts or how much money. It only sees the
        contracts PNCP published on the days listed in publicacoesCarregadas.""")
    ToolResult totaisDoOrgao(Period period) {
        ToolError problem = Periods.problem(period.de(), period.ate());
        if (problem != null) {
            return problem;
        }
        String cnpj = Periods.document(period.orgaoCnpj());
        List<String> coverage = coverage(cnpj);
        return db.sql("""
                SELECT count(*) AS contratos, coalesce(sum(valor_global), 0) AS total,
                       (percentile_cont(0.5) WITHIN GROUP (ORDER BY valor_global))::numeric(18,2) AS mediana,
                       min(data_assinatura) AS primeira, max(data_assinatura) AS ultima
                FROM contrato
                WHERE orgao_cnpj = :cnpj AND data_assinatura BETWEEN :de AND :ate""")
            .param("cnpj", cnpj)
            .param("de", period.de())
            .param("ate", period.ate())
            .query((row, n) -> new Totals(row.getLong("contratos"), row.getBigDecimal("total"),
                    row.getBigDecimal("mediana"), date(row, "primeira"), date(row, "ultima"), coverage))
            .single();
    }

    @Tool(description = """
        List an agency's largest contracts in a period, at most 10, each with the supplier's
        name and CNPJ or CPF.""")
    ToolResult maioresContratos(Period period, @ToolParam(description = "1 to 10") int limite) {
        ToolError problem = Periods.problem(period.de(), period.ate());
        if (problem != null) {
            return problem;
        }
        if (limite < 1 || limite > MAX_CONTRACTS) {
            return new ToolError("limite goes from 1 to 10");
        }
        String cnpj = Periods.document(period.orgaoCnpj());
        return new Contracts(db.sql("""
                SELECT numero_controle_pncp, fornecedor_nome, fornecedor_ni, left(objeto, :chars) AS objeto,
                       valor_global, data_assinatura
                FROM contrato
                WHERE orgao_cnpj = :cnpj AND data_assinatura BETWEEN :de AND :ate
                ORDER BY valor_global DESC NULLS LAST, numero_controle_pncp
                LIMIT :limite""")
            .param("chars", MAX_OBJECT_CHARS)
            .param("cnpj", cnpj)
            .param("de", period.de())
            .param("ate", period.ate())
            .param("limite", limite)
            .query((row, n) -> new ContractSummary(row.getString("numero_controle_pncp"),
                    row.getString("fornecedor_nome"), row.getString("fornecedor_ni"), row.getString("objeto"),
                    row.getBigDecimal("valor_global"), date(row, "data_assinatura")))
            .list(), coverage(cnpj));
    }

    @Tool(description = """
        Rank an agency's suppliers by the total value of the contracts signed in a period,
        at most 10. Use it for questions about the biggest or main suppliers: a supplier
        with many small contracts can rank above the one with the largest contract.""")
    ToolResult maioresFornecedores(Period period, @ToolParam(description = "1 to 10") int limite) {
        ToolError problem = Periods.problem(period.de(), period.ate());
        if (problem != null) {
            return problem;
        }
        if (limite < 1 || limite > MAX_SUPPLIERS) {
            return new ToolError("limite goes from 1 to 10");
        }
        String cnpj = Periods.document(period.orgaoCnpj());
        return new Suppliers(db.sql("""
                SELECT fornecedor_ni, max(fornecedor_nome) AS nome, count(*) AS contratos,
                       coalesce(sum(valor_global), 0) AS total
                FROM contrato
                WHERE orgao_cnpj = :cnpj AND data_assinatura BETWEEN :de AND :ate AND fornecedor_ni IS NOT NULL
                GROUP BY fornecedor_ni
                ORDER BY total DESC, fornecedor_ni
                LIMIT :limite""")
            .param("cnpj", cnpj)
            .param("de", period.de())
            .param("ate", period.ate())
            .param("limite", limite)
            .query((row, n) -> new SupplierTotal(row.getString("fornecedor_ni"), row.getString("nome"),
                    row.getLong("contratos"), row.getBigDecimal("total")))
            .list(), coverage(cnpj));
    }

    @Tool(description = """
        Compare two suppliers: number of contracts, total value and agencies served.
        Take their CNPJ or CPF from maioresFornecedores.""")
    ToolResult compararFornecedores(@ToolParam(description = "CNPJ or CPF of the first supplier") String niA,
            @ToolParam(description = "CNPJ or CPF of the second supplier") String niB, LocalDate de, LocalDate ate) {
        ToolError problem = Periods.problem(de, ate);
        if (problem != null) {
            return problem;
        }
        return new SupplierComparison(supplier(Periods.document(niA), de, ate),
                supplier(Periods.document(niB), de, ate), coverage(""));
    }

    private Supplier supplier(String ni, LocalDate de, LocalDate ate) {
        String filter = "FROM contrato WHERE fornecedor_ni = :ni AND data_assinatura BETWEEN :de AND :ate";
        List<String> largest = db.sql("SELECT max(orgao_nome) " + filter
                + " GROUP BY orgao_cnpj ORDER BY sum(valor_global) DESC NULLS LAST LIMIT " + MAX_AGENCIES)
            .param("ni", ni)
            .param("de", de)
            .param("ate", ate)
            .query(String.class)
            .list();
        return db.sql("SELECT max(fornecedor_nome) AS nome, count(*) AS contratos, "
                + "coalesce(sum(valor_global), 0) AS total, count(DISTINCT orgao_cnpj) AS orgaos " + filter)
            .param("ni", ni)
            .param("de", de)
            .param("ate", ate)
            .query((row, n) -> new Supplier(ni, row.getString("nome"), row.getLong("contratos"),
                    row.getBigDecimal("total"), row.getLong("orgaos"), largest))
            .single();
    }

    /**
     * The publication days loaded for an agency, as ranges. A minimum and a maximum would
     * hide the days in between that nobody downloaded.
     */
    private List<String> coverage(String cnpj) {
        List<LocalDate[]> ranges = new ArrayList<>();
        db.sql("SELECT de, ate FROM contrato_carga WHERE orgao_cnpj IN ('', :cnpj) ORDER BY de, ate")
            .param("cnpj", cnpj)
            .query((row, n) -> new LocalDate[] { row.getDate("de").toLocalDate(), row.getDate("ate").toLocalDate() })
            .list()
            .forEach(next -> {
                LocalDate[] last = ranges.isEmpty() ? null : ranges.getLast();
                if (last == null || next[0].isAfter(last[1].plusDays(1))) {
                    ranges.add(next);
                }
                else if (next[1].isAfter(last[1])) {
                    last[1] = next[1];
                }
            });
        return ranges.stream()
            .map(range -> range[0].equals(range[1]) ? range[0].toString() : range[0] + " a " + range[1])
            .toList();
    }

    private static @Nullable LocalDate date(ResultSet row, String column) throws SQLException {
        var date = row.getDate(column);
        return date == null ? null : date.toLocalDate();
    }

    private static String plain(@Nullable String text) {
        return text == null ? ""
            : Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
