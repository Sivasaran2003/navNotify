package com.siva.navNotify.service;

import com.siva.navNotify.dto.TelegramUpdate;
import com.siva.navNotify.entity.Fund;
import com.siva.navNotify.entity.User;
import com.siva.navNotify.entity.Watchlist;
import com.siva.navNotify.repository.FundRepository;
import com.siva.navNotify.repository.UserRepository;
import com.siva.navNotify.repository.WatchlistRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service responsible for parsing and executing Telegram bot commands.
 * Currently supports:
 *   /add {schemeCode} — Adds a mutual fund scheme to the user's watchlist.
 */
@Service
public class TelegramCommandService {

    private static final Logger log = LoggerFactory.getLogger(TelegramCommandService.class);

    private final UserRepository userRepository;
    private final FundRepository fundRepository;
    private final WatchlistRepository watchlistRepository;
    private final TelegramBotClientService telegramBotClientService;

    public TelegramCommandService(
            UserRepository userRepository,
            FundRepository fundRepository,
            WatchlistRepository watchlistRepository,
            TelegramBotClientService telegramBotClientService
    ) {
        this.userRepository = userRepository;
        this.fundRepository = fundRepository;
        this.watchlistRepository = watchlistRepository;
        this.telegramBotClientService = telegramBotClientService;
    }

    /**
     * Entry point for processing an incoming Telegram update.
     * Extracts the chat ID and message text, then routes to the appropriate command handler.
     *
     * @param update the incoming Telegram update payload
     */
    @Transactional
    public void processUpdate(TelegramUpdate update) {
        // Guard: ignore updates without a message or text (e.g., edited messages, stickers).
        if (update.message() == null || update.message().text() == null) {
            log.debug("Ignoring update with no message or text. updateId={}", update.updateId());
            return;
        }

        String chatId = String.valueOf(update.message().chat().id());
        String text = update.message().text().trim();

        log.info("Processing command from chatId={}: \"{}\"", chatId, text);

        // Route commands based on the first word.
        if (text.startsWith("/add")) {
            handleAddCommand(chatId, text);
        } else {
            // Unknown command — send a helpful reply.
            telegramBotClientService.sendMessage(chatId,
                    "Unknown command. Use `/add <schemeCode>` to track a mutual fund.");
            log.info("Unknown command from chatId={}: \"{}\"", chatId, text);
        }
    }

    /**
     * Handles the /add command.
     * Parses the scheme code, ensures the user and fund exist, and creates a watchlist entry.
     *
     * @param chatId the Telegram chat ID of the user
     * @param text   the full message text (e.g., "/add 120503")
     */
    private void handleAddCommand(String chatId, String text) {
        // Step 1: Parse the scheme code from the command text.
        Long schemeCode = parseSchemeCode(text);
        if (schemeCode == null) {
            telegramBotClientService.sendMessage(chatId,
                    "Invalid format. Usage: `/add <schemeCode>`\nExample: `/add 120503`");
            log.warn("Invalid /add command from chatId={}: \"{}\"", chatId, text);
            return;
        }

        log.info("Adding scheme {} to watchlist for chatId={}", schemeCode, chatId);

        // Step 2: Find the user by chatId, or create a new one if they don't exist.
        User user = userRepository.findByTelegramChatId(chatId)
                .orElseGet(() -> {
                    log.info("New user detected. Creating user for chatId={}", chatId);
                    User newUser = User.builder()
                            .telegramChatId(chatId)
                            .build();
                    return userRepository.save(newUser);
                });

        // Step 3: Find the fund by schemeCode, or create a placeholder if it doesn't exist.
        Fund fund = fundRepository.findById(schemeCode)
                .orElseGet(() -> {
                    log.info("Fund not found in DB. Creating placeholder for schemeCode={}", schemeCode);
                    Fund newFund = Fund.builder()
                            .schemeCode(schemeCode)
                            .build();
                    return fundRepository.save(newFund);
                });

        // Step 4: Check if this user already has this fund in their watchlist.
        boolean alreadyExists = watchlistRepository.existsByUserAndFund(user, fund);
        if (alreadyExists) {
            telegramBotClientService.sendMessage(chatId,
                    "Scheme `" + schemeCode + "` is already in your watchlist.");
            log.info("Scheme {} already in watchlist for chatId={}", schemeCode, chatId);
            return;
        }

        // Step 5: Create a new watchlist entry with the default 2.0% drop threshold.
        Watchlist watchlistEntry = Watchlist.builder()
                .user(user)
                .fund(fund)
                .targetDropPercentage(2.0)
                .build();
        watchlistRepository.save(watchlistEntry);

        log.info("Successfully added scheme {} to watchlist for chatId={}", schemeCode, chatId);

        // Step 6: Send confirmation message to the user.
        telegramBotClientService.sendMessage(chatId,
                "Success! Scheme `" + schemeCode + "` added to your watchlist.\n"
                        + "You'll be notified when it drops by 2% or more.");
    }

    /**
     * Parses the scheme code from the /add command text.
     * Expected format: "/add 120503" or "/add  120503" (extra spaces tolerated).
     *
     * @param text the full command text
     * @return the parsed scheme code, or null if parsing fails
     */
    private Long parseSchemeCode(String text) {
        try {
            // Split on whitespace and expect at least two parts: ["/add", "120503"]
            String[] parts = text.split("\\s+");
            if (parts.length < 2) {
                return null;
            }
            return Long.parseLong(parts[1]);
        } catch (NumberFormatException e) {
            log.debug("Failed to parse scheme code from text: \"{}\"", text);
            return null;
        }
    }
}

