package com.siva.navNotify.service;

import com.siva.navNotify.dto.MfApiResponse;
import com.siva.navNotify.exception.MfApiServerException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Synchronous client for the MF API (https://api.mfapi.in).
 * Configured with Spring Retry to handle transient server errors gracefully.
 */
@Service
public class MfApiClientService {

    private static final Logger log = LoggerFactory.getLogger(MfApiClientService.class);
    private static final String BASE_URL = "https://api.mfapi.in";

    private final RestClient restClient;

    public MfApiClientService(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.baseUrl(BASE_URL).build();
    }

    /**
     * Fetches the latest NAV for the given mutual fund scheme code.
     * Retries up to 3 times with a 2-second backoff on server errors.
     * Client errors (4xx) are NOT retried — they indicate a bad request.
     *
     * @param schemeCode the AMFI scheme code
     * @return the latest NAV as a String, or null if all retries are exhausted
     */
    @Retryable(
            retryFor = MfApiServerException.class,
            maxAttempts = 3,
            backoff = @Backoff(delay = 2000)
    )
    public String fetchLatestNav(Long schemeCode) {
        log.info("Fetching latest NAV for scheme {} ...", schemeCode);

        MfApiResponse apiResponse = restClient.get()
                .uri("/mf/{schemeCode}/latest", schemeCode)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                    // 4xx errors are non-retryable — throw a standard RuntimeException.
                    throw new RuntimeException(
                            "MF API client error [" + response.getStatusCode() + "] for scheme: " + schemeCode);
                })
                .onStatus(HttpStatusCode::is5xxServerError, (request, response) -> {
                    // 5xx errors are transient — throw our custom retryable exception.
                    throw new MfApiServerException(
                            "MF API server error [" + response.getStatusCode() + "] for scheme: " + schemeCode);
                })
                .body(MfApiResponse.class);

        // Validate that we received NAV data.
        if (apiResponse == null || apiResponse.data() == null || apiResponse.data().isEmpty()) {
            throw new MfApiServerException("No NAV data returned for scheme code: " + schemeCode);
        }

        String latestNav = apiResponse.data().get(0).nav();
        log.info("Fetched latest NAV for scheme {}: {}", schemeCode, latestNav);
        return latestNav;
    }

    /**
     * Recovery method invoked after all retry attempts for MfApiServerException are exhausted.
     * Logs the failure and returns null so the batch job can continue processing other schemes.
     *
     * @param e          the exception from the last failed attempt
     * @param schemeCode the scheme code that failed
     * @return null as a fallback value
     */
    @Recover
    public String recoverFetchLatestNav(MfApiServerException e, Long schemeCode) {
        log.error("All retry attempts exhausted for scheme {}. Error: {}", schemeCode, e.getMessage());
        return null;
    }
}
