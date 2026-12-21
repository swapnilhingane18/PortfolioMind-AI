package com.swapnil.portfolioai.dto;

import java.nio.charset.StandardCharsets;
import java.util.Set;

/** The only profile fields a visitor may fetch directly. */
public record WidgetSettings(String name, String theme, String color, String welcome) {
    public WidgetSettings {
        name = clean(name, 60);
        welcome = clean(welcome, 300);
        if (name.contains("\n") || theme == null || !Set.of("auto", "light", "dark").contains(theme)
                || color == null || !color.matches("#[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("Invalid chatbot name, theme or color.");
        }
    }

    private static String clean(String value, int max) {
        if (value == null || value.isBlank() || value.length() > max
                || !StandardCharsets.UTF_8.newEncoder().canEncode(value)
                || value.chars().anyMatch(c -> Character.isISOControl(c) && c != '\n')) {
            throw new IllegalArgumentException("Invalid chatbot name or welcome message.");
        }
        return value.strip();
    }
}
