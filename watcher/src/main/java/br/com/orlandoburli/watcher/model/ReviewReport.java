package br.com.orlandoburli.watcher.model;

import java.time.LocalDate;
import java.util.List;

public record ReviewReport(String agency, String cnpj, LocalDate from, LocalDate to, List<Finding> findings,
        ReviewCost cost) {
}
