package br.com.orlandoburli.procurement.model.chat;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * The answer the model has to produce. The record is used twice: Spring AI derives the
 * JSON schema from it (only {@code @Nullable} fields are optional), and Bean Validation
 * checks the parsed result for rules a schema cannot express.
 */
public record Answer(
    @NotBlank String text,
    @NotNull @Size(max = 10) List<@Valid Citation> citations,
    @NotNull Confidence confidence,
    @Nullable String caveat) {
}
