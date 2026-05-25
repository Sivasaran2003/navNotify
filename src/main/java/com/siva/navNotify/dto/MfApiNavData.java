package com.siva.navNotify.dto;

/**
 * Represents a single NAV data point from the MF API response.
 */
public record MfApiNavData(
        String date,
        String nav
) {
}

