package br.com.orlandoburli.procurement.model.chat;

import java.util.List;
import java.util.Set;

import br.com.orlandoburli.procurement.model.chat.RetrievedSources;

public record StoredConversation(String question, String model, List<StoredMessage> prompt, StoredMessage reply, Set<String> awaiting,
        RetrievedSources sources) {
}
