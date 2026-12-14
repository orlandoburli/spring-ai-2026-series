package br.com.orlandoburli.procurement.chat;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

/** A person's decision on one tool call. The message of a denial is read by the model. */
record Decision(@NotBlank String chave, boolean permitir, @Nullable String mensagem) {
}
