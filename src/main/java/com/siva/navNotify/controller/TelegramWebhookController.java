package com.siva.navNotify.controller;

import com.siva.navNotify.dto.TelegramUpdate;
import com.siva.navNotify.service.TelegramCommandService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Inbound webhook controller for Telegram Bot updates.
 * Telegram sends a POST request here whenever a user messages the bot.
 */
@RestController
@RequestMapping("/api/telegram")
public class TelegramWebhookController {

    private static final Logger log = LoggerFactory.getLogger(TelegramWebhookController.class);

    private final TelegramCommandService telegramCommandService;

    public TelegramWebhookController(TelegramCommandService telegramCommandService) {
        this.telegramCommandService = telegramCommandService;
    }

    /**
     * Receives incoming Telegram updates and delegates processing to the command service.
     * Always returns HTTP 200 OK so Telegram knows the message was received successfully.
     *
     * @param update the deserialized Telegram update payload
     * @return 200 OK
     */
    @PostMapping("/webhook")
    public ResponseEntity<Void> handleWebhook(@RequestBody TelegramUpdate update) {
        log.info("Received Telegram update: updateId={}", update.updateId());

        // Delegate processing asynchronously-safe; exceptions are caught internally.
        telegramCommandService.processUpdate(update);

        // Always return 200 to acknowledge receipt to Telegram.
        return ResponseEntity.ok().build();
    }
}

