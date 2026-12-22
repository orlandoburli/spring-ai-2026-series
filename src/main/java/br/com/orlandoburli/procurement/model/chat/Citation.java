package br.com.orlandoburli.procurement.model.chat;

import jakarta.validation.constraints.NotBlank;

/** A source behind an answer, for example "Lei 14.133/2021" and "art. 75". */
public record Citation(@NotBlank String document, @NotBlank String reference) {
}
