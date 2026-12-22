package br.com.orlandoburli.procurement.model.chat;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

/** A person's decision on one tool call. The message of a denial is read by the model. */
public record Decision(@NotBlank String key, boolean allow, @Nullable String message) {
}
