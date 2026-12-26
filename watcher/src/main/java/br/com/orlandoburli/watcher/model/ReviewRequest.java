package br.com.orlandoburli.watcher.model;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/**
 * The A2A task's input. {@code agency} is a CNPJ or part of a name; without dates the
 * last days of the configured window are reviewed.
 */
public record ReviewRequest(String agency, @Nullable LocalDate from, @Nullable LocalDate to) {
}
