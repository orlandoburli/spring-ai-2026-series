package br.com.orlandoburli.procurement.model.ingest;

import java.util.List;

/** The two columns of the annex, row by row. */
public record ValuesAnnex(List<String> provisions, List<String> values) {
}
