package com.swapnil.portfolioai.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeminiClientConfigTest {

    private final GeminiClientConfig config =
            new GeminiClientConfig();

    @Test
    void shouldRejectBlankApiKey() {
        assertThrows(IllegalArgumentException.class,
                () -> config.googleGenAiClient(
                        " ", 10000, 2, 1.0));
    }

    @Test
    void shouldRejectZeroTimeout() {
        assertThrows(IllegalArgumentException.class,
                () -> config.googleGenAiClient(
                        "test-key", 0, 2, 1.0));
    }

    @Test
    void shouldRejectNegativeTimeout() {
        assertThrows(IllegalArgumentException.class,
                () -> config.googleGenAiClient(
                        "test-key", -1, 2, 1.0));
    }

    @Test
    void shouldRejectZeroAttempts() {
        assertThrows(IllegalArgumentException.class,
                () -> config.googleGenAiClient(
                        "test-key", 10000, 0, 1.0));
    }

    @Test
    void shouldRejectExcessiveAttempts() {
        assertThrows(IllegalArgumentException.class,
                () -> config.googleGenAiClient(
                        "test-key", 10000, 6, 1.0));
    }

    @Test
    void shouldRejectNegativeRetryDelay() {
        assertThrows(IllegalArgumentException.class,
                () -> config.googleGenAiClient(
                        "test-key", 10000, 2, -1.0));
    }

    @Test
    void shouldRejectInvalidRetryDelay() {
        assertThrows(IllegalArgumentException.class,
                () -> config.googleGenAiClient(
                        "test-key", 10000, 2, Double.NaN));
    }

    @Test
    void shouldCreateClientWithValidConfiguration() {
        try (var client = config.googleGenAiClient(
                "test-key", 10000, 2, 1.0)) {

            assertNotNull(client);
        }
    }
}
