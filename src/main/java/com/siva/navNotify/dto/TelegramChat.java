package com.siva.navNotify.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Maps the "chat" object inside a Telegram message.
 * Example: { "id": 123456789 }
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TelegramChat(
        @JsonProperty("id") Long id
) {
}

