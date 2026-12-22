package br.com.orlandoburli.procurement.model.chat;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;

public record ModelExchange(ChatClientRequest request, ChatClientResponse response) {
}
