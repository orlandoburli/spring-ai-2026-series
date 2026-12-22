package br.com.orlandoburli.procurement.model.chat;

import java.util.List;

/** The shape of a JSON answer. */
public record Answer(String text, List<String> sources) {
}
