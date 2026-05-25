package com.siva.navNotify.service;

import com.siva.navNotify.dto.TelegramSendMessageRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Synchronous client for the Telegram Bot API.
 */
@Service
public class TelegramBotClientService {

    private static final Logger log = LoggerFactory.getLogger(TelegramBotClientService.class);
    private static final String TELEGRAM_API_BASE = "https://api.telegram.org";

    private final RestClient restClient;

    public TelegramBotClientService(
            RestClient.Builder restClientBuilder,
            @Value("${telegram.bot.token}") String botToken
    ) {
        this.restClient = restClientBuilder
                .baseUrl(TELEGRAM_API_BASE + "/bot" + botToken)
                .build();
    }

    /**
     * Sends a Markdown-formatted message to a Telegram chat.
     *
     * @param chatId      the target chat ID
     * @param messageText the message content (supports Markdown)
     * @return the Telegram API response body as a String
     * @throws RuntimeException if the Telegram API returns an error
     */
    public String sendMessage(String chatId, String messageText) {
        TelegramSendMessageRequest payload = new TelegramSendMessageRequest(chatId, messageText);

        String response = restClient.post()
                .uri("/sendMessage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (request, resp) -> {
                    throw new RuntimeException(
                            "Telegram API client error [" + resp.getStatusCode() + "]");
                })
                .onStatus(HttpStatusCode::is5xxServerError, (request, resp) -> {
                    throw new RuntimeException(
                            "Telegram API server error [" + resp.getStatusCode() + "]");
                })
                .body(String.class);

        log.info("Telegram message sent to chat {}", chatId);
        return response;
    }
}
