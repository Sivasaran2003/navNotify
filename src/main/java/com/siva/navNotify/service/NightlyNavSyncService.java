package com.siva.navNotify.service;

import com.siva.navNotify.entity.Fund;
import com.siva.navNotify.entity.Watchlist;
import com.siva.navNotify.repository.FundRepository;
import com.siva.navNotify.repository.WatchlistRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Nightly batch job that syncs the latest NAV for all tracked mutual funds
 * and sends Telegram alerts to users when a significant price drop is detected.
 *
 * Runs every day at 11:00 PM IST (Asia/Kolkata).
 */
@Service
public class NightlyNavSyncService {

    private static final Logger log = LoggerFactory.getLogger(NightlyNavSyncService.class);

    /**
     * Minimum percentage drop threshold to trigger a notification.
     * If a fund drops by this percentage or more, all watchers are alerted.
     */
    private static final double DEFAULT_DROP_THRESHOLD = 2.0;

    private final FundRepository fundRepository;
    private final WatchlistRepository watchlistRepository;
    private final MfApiClientService mfApiClientService;
    private final TelegramBotClientService telegramBotClientService;
    private final TelegramMessageQueueService telegramMessageQueueService;

    public NightlyNavSyncService(
            FundRepository fundRepository,
            WatchlistRepository watchlistRepository,
            MfApiClientService mfApiClientService,
            TelegramBotClientService telegramBotClientService,
            TelegramMessageQueueService telegramMessageQueueService
    ) {
        this.fundRepository = fundRepository;
        this.watchlistRepository = watchlistRepository;
        this.mfApiClientService = mfApiClientService;
        this.telegramBotClientService = telegramBotClientService;
        this.telegramMessageQueueService = telegramMessageQueueService;
    }

    /**
     * Scheduled batch method that runs at 11 PM IST every day.
     *
     * Steps:
     * 1. Fetch all distinct scheme codes from the funds table.
     * 2. For each scheme code, fetch the latest NAV from the external MF API.
     * 3. Calculate the percentage change from the stored NAV.
     * 4. Update the fund record in the database with the new NAV and timestamp.
     * 5. If the drop meets or exceeds the threshold, notify all watching users via Telegram.
     */
    @Scheduled(cron = "0 0 23 * * *", zone = "Asia/Kolkata")
    public void syncFundsAndNotifyUsers() {
        log.info("=== Nightly NAV Sync Job Started ===");

        // Step 1: Get all distinct scheme codes that exist in our funds table.
        List<Long> schemeCodes = fundRepository.findDistinctSchemeCodes();
        log.info("Found {} distinct scheme codes to process.", schemeCodes.size());

        // Step 2: Iterate over each scheme code and process it.
        for (Long schemeCode : schemeCodes) {
            try {
                processScheme(schemeCode);
            } catch (Exception e) {
                // Log the error but continue processing other schemes — don't let one failure
                // halt the entire batch.
                log.error("Error processing scheme code {}: {}", schemeCode, e.getMessage(), e);
            }
        }

        log.info("=== Nightly NAV Sync Job Completed ===");
    }

    /**
     * Processes a single mutual fund scheme:
     * - Fetches the latest NAV from the MF API.
     * - Compares it to the stored value.
     * - Updates the database.
     * - Sends alerts if a significant drop is detected.
     *
     * @param schemeCode the AMFI scheme code to process
     */
    private void processScheme(Long schemeCode) {
        // Fetch the latest NAV from the external API.
        String latestNavStr = mfApiClientService.fetchLatestNav(schemeCode);

        if (latestNavStr == null || latestNavStr.isBlank()) {
            log.warn("Received null/blank NAV for scheme code {}. Skipping.", schemeCode);
            return;
        }

        // Parse the NAV string to a double value.
        double newNav = Double.parseDouble(latestNavStr);

        // Retrieve the fund entity from the database.
        Fund fund = fundRepository.findById(schemeCode).orElse(null);
        if (fund == null) {
            log.warn("Fund with scheme code {} not found in database. Skipping.", schemeCode);
            return;
        }

        // Store the old NAV before updating, so we can compute the drop percentage.
        Double oldNav = fund.getLatestNav();

        // Step 4: Update the fund record with the new NAV and current timestamp.
        fund.setLatestNav(newNav);
        fund.setLastUpdated(LocalDateTime.now());
        fundRepository.save(fund);
        log.info("Updated scheme {} — Old NAV: {}, New NAV: {}", schemeCode, oldNav, newNav);

        // Step 5: Calculate the percentage drop (only meaningful if we had a previous NAV).
        if (oldNav == null || oldNav == 0.0) {
            log.info("No previous NAV for scheme {}. Skipping drop calculation.", schemeCode);
            return;
        }

        double dropPercentage = ((oldNav - newNav) / oldNav) * 100.0;
        log.info("Scheme {} drop percentage: {}%", schemeCode, String.format("%.2f", dropPercentage));

        // Only send alerts if the fund actually dropped (positive dropPercentage means a decline).
        if (dropPercentage < DEFAULT_DROP_THRESHOLD) {
            return;
        }

        // Step 6: Find all users who have this fund in their watchlist.
        List<Watchlist> watchers = watchlistRepository.findAllByFundSchemeCode(schemeCode);
        if (watchers.isEmpty()) {
            log.info("No users watching scheme {}. No notifications to send.", schemeCode);
            return;
        }

        // Step 7: Format and send the alert message to each watching user.
        String formattedDrop = String.format("%.2f", dropPercentage);
        String message = String.format(
                "\uD83D\uDCC9 *Market Dip Alert!*\n`%s` dropped by *%s%%* today.",
                fund.getSchemeName(),
                formattedDrop
        );

        for (Watchlist watchlistEntry : watchers) {
            // Check the user's custom threshold — each user might set their own sensitivity.
            double userThreshold = watchlistEntry.getTargetDropPercentage() != null
                    ? watchlistEntry.getTargetDropPercentage()
                    : DEFAULT_DROP_THRESHOLD;

            if (dropPercentage < userThreshold) {
                // This user's threshold hasn't been reached; skip them.
                continue;
            }

            String chatId = watchlistEntry.getUser().getTelegramChatId();
            try {
                // Enqueue the notification for rate-limited delivery.
                telegramMessageQueueService.enqueueMessage(chatId, message);
                log.info("Notification enqueued for chatId {} for scheme {}", chatId, schemeCode);
            } catch (Exception e) {
                log.error("Failed to enqueue notification for chatId {} for scheme {}: {}",
                        chatId, schemeCode, e.getMessage());
            }
        }
    }
}
