package com.swapnil.portfolioai.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ConversationTokenServiceTest {

    private final ConversationTokenService service =
            new ConversationTokenService();

    @Test
    void shouldGenerateValidToken() {

        String token = service.generateToken();

        assertTrue(service.isValidToken(token));
        assertEquals(67, token.length());
        assertTrue(token.startsWith("pm_"));
    }

    @Test
    void shouldGenerateDistinctTokens() {

        Set<String> tokens = new HashSet<>();

        for (int i = 0; i < 1000; i++) {
            assertTrue(tokens.add(service.generateToken()));
        }

        assertEquals(1000, tokens.size());
    }

    @Test
    void shouldGenerateValidHash() {

        String token = service.generateToken();

        String hash = service.hashToken(token);

        assertEquals(64, hash.length());
        assertTrue(hash.matches("[0-9a-f]{64}"));
    }

    @Test
    void shouldProduceConsistentHash() {

        String token = service.generateToken();

        assertEquals(
                service.hashToken(token),
                service.hashToken(token)
        );
    }

    @Test
    void shouldProduceDifferentHashes() {

        assertNotEquals(
                service.hashToken(service.generateToken()),
                service.hashToken(service.generateToken())
        );
    }

    @Test
    void shouldRejectNullToken() {

        assertFalse(service.isValidToken(null));

        assertThrows(IllegalArgumentException.class,
                () -> service.hashToken(null));
    }

    @Test
    void shouldRejectBlankToken() {

        assertFalse(service.isValidToken("   "));
    }

    @Test
    void shouldRejectMalformedToken() {

        assertFalse(service.isValidToken("invalid-token"));

        assertThrows(IllegalArgumentException.class,
                () -> service.hashToken("invalid-token"));
    }

    @Test
    void shouldRejectHashAsRawToken() {

        String hash = service.hashToken(
                service.generateToken()
        );

        assertFalse(service.isValidToken(hash));
    }

    @Test
    void shouldRejectIncorrectPrefix() {

        assertFalse(service.isValidToken(
                "xx_" + "a".repeat(64)
        ));
    }
}
