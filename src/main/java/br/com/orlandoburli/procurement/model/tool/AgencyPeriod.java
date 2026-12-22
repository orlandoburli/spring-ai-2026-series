package br.com.orlandoburli.procurement.model.tool;

import java.time.LocalDate;

public record AgencyPeriod(String agencyCnpj, LocalDate from, LocalDate to) {
}
