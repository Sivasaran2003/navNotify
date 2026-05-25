package com.siva.navNotify.dto;

import java.util.List;
import java.util.Map;

/**
 * Maps the JSON response from https://api.mfapi.in/mf/{schemeCode}/latest.
 * The response contains "meta" (scheme info) and "data" (list of NAV entries).
 */
public record MfApiResponse(
        Map<String, String> meta,
        List<MfApiNavData> data,
        String status
) {
}

