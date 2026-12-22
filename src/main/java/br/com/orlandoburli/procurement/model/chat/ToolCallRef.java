package br.com.orlandoburli.procurement.model.chat;

import java.util.List;

/** A tool call by its name and the identifiers and dates it was given. */
public record ToolCallRef(String name, List<String> arguments) {
}
