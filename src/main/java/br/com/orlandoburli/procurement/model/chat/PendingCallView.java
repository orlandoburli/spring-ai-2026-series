package br.com.orlandoburli.procurement.model.chat;

import java.util.Map;

public record PendingCallView(String key, String tool, Map<String, Object> arguments) {
}
