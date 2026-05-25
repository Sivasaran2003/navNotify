package com.siva.navNotify.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Maps the "message" object inside a Telegram update.
 * Example: { "message_id": 1, "chat": { ... }, "text": "/add 120503" }
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TelegramMessage(
        @JsonProperty("message_id") Long messageId,
        @JsonProperty("chat") TelegramChat chat,
        @JsonProperty("text") String text
) {
}

