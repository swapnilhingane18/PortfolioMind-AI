package com.swapnil.portfolioai.config;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

final class WidgetOrigins {
    private WidgetOrigins() {}

    static List<String> parse(String csv) {
        if (csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(",", -1))
                .map(String::strip)
                .map(WidgetOrigins::validate)
                .distinct()
                .toList();
    }

    private static String validate(String origin) {
        URI value = URI.create(origin);
        if (!("https".equalsIgnoreCase(value.getScheme()) || "http".equalsIgnoreCase(value.getScheme()))
                || value.getHost() == null || value.getRawUserInfo() != null
                || value.getRawQuery() != null || value.getRawFragment() != null
                || !value.getRawPath().isEmpty() || origin.endsWith(":")
                || value.getPort() == 0 || value.getPort() > 65535
                || origin.contains("*") || origin.contains("%")) {
            throw new IllegalArgumentException("Use exact HTTP(S) origins without paths in WIDGET_ALLOWED_ORIGINS");
        }
        return origin.toLowerCase(Locale.ROOT);
    }
}
