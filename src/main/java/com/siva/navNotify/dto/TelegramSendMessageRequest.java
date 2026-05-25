package com.siva.navNotify.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Payload for Telegram Bot API sendMessage endpoint.
 */
public record TelegramSendMessageRequest(
        @JsonProperty("chat_id") String chatId,
        @JsonProperty("text") String text,
        @JsonProperty("parse_mode") String parseMode
) {
    public TelegramSendMessageRequest(String chatId, String text) {
        this(chatId, text, "Markdown");
    }
}

