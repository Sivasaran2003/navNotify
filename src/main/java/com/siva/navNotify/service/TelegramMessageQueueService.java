package com.siva.navNotify.service;

import com.siva.navNotify.dto.TelegramSendMessageRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Rate-limited message queue for outbound Telegram messages.
 *
 * Messages are enqueued by other services and dispatched at a controlled rate
 * (one message every 100ms = ~10 messages/second) to respect Telegram's API
 * rate limits (max 30 msg/sec; we throttle to 10 for safety).
 */
@Service
public class TelegramMessageQueueService {

    private static final Logger log = LoggerFactory.getLogger(TelegramMessageQueueService.class);

    /**
     * Thread-safe in-memory queue holding pending Telegram messages.
     */
    private final BlockingQueue<TelegramSendMessageRequest> messageQueue = new LinkedBlockingQueue<>();

    private final TelegramBotClientService telegramBotClientService;

    public TelegramMessageQueueService(TelegramBotClientService telegramBotClientService) {
        this.telegramBotClientService = telegramBotClientService;
    }

    /**
     * Enqueues a message for rate-limited delivery.
     *
     * @param chatId the Telegram chat ID to send the message to
     * @param text   the message text (Markdown supported)
     */
    public void enqueueMessage(String chatId, String text) {
        TelegramSendMessageRequest request = new TelegramSendMessageRequest(chatId, text);
        messageQueue.offer(request);
        log.debug("Message enqueued for chatId={}. Queue size: {}", chatId, messageQueue.size());
    }

    /**
     * Background worker that polls one message from the queue every 100ms and sends it.
     * This ensures a maximum throughput of ~10 messages per second.
     */
    @Scheduled(fixedDelay = 100)
    public void processQueue() {
        TelegramSendMessageRequest message = messageQueue.poll();

        if (message == null) {
            // Queue is empty — nothing to do this cycle.
            return;
        }

        try {
            telegramBotClientService.sendMessage(message.chatId(), message.text());
            log.debug("Message sent to chatId={}. Remaining in queue: {}", message.chatId(), messageQueue.size());
        } catch (Exception e) {
            log.error("Failed to send queued message to chatId={}: {}", message.chatId(), e.getMessage());
            // Optionally re-enqueue for retry (not implemented to avoid infinite loops).
        }
    }

    /**
     * Returns the current number of pending messages in the queue.
     * Useful for monitoring/health checks.
     */
    public int getPendingCount() {
        return messageQueue.size();
    }
}

