package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.ConversationMessage;
import com.swapnil.portfolioai.dto.ConversationSession;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "ingest.enabled=false",
        "spring.flyway.enabled=false",
        "MEMORY_ENABLED=true",
        "MEMORY_WINDOW_SIZE=4",
        "MEMORY_EXPIRY_HOURS=24"
})
@Transactional
@EnabledIfSystemProperty(
        named = "liveConversation",
        matches = "true"
)
class ConversationMemoryServiceIntegrationTest {

    @Autowired
    private ConversationMemoryService memory;

    @Autowired
    private ConversationTokenService tokens;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private ConversationSession session;
    private UUID id;
    private String token;

    @BeforeEach
    void setUp() {

        session = memory.createSession();

        id = session.conversationId();
        token = session.ownerToken();
    }

    @Test
    void shouldCreateValidSession() {

        assertTrue(memory.isEnabled());
        assertNotNull(id);
        assertTrue(tokens.isValidToken(token));
    }

    @Test
    void shouldStoreOnlyTokenHash() {

        String storedHash = jdbcTemplate.queryForObject("""
                SELECT owner_token_hash
                FROM conversations
                WHERE id = ?
                """, String.class, id);

        assertNotEquals(token, storedHash);
        assertEquals(tokens.hashToken(token), storedHash);
    }

    @Test
    void shouldReturnEmptyHistoryForNewSession() {

        var history = memory.getHistory(id, token);

        assertTrue(history.isPresent());
        assertTrue(history.orElseThrow().isEmpty());
    }

    @Test
    void shouldSaveAndRetrieveExchange() {

        assertTrue(memory.saveExchange(
                id, token,
                "What is Java?",
                "Java is a programming language."
        ));

        var history = memory.getHistory(id, token)
                .orElseThrow();

        assertEquals(2, history.size());

        assertEquals("USER", history.get(0).role());
        assertEquals("ASSISTANT", history.get(1).role());

        assertEquals(
                "What is Java?",
                history.get(0).content()
        );
    }

    @Test
    void shouldRespectConfiguredMemoryWindow() {

        for (int i = 1; i <= 5; i++) {
            assertTrue(memory.saveExchange(
                    id, token, "Q" + i, "A" + i
            ));
        }

        var history = memory.getHistory(id, token)
                .orElseThrow();

        assertEquals(4, history.size());

        assertEquals(
                List.of("Q4", "A4", "Q5", "A5"),
                history.stream()
                        .map(ConversationMessage::content)
                        .toList()
        );
    }

    @Test
    void shouldPreventUnauthorizedAccess() {

        String wrongToken = tokens.generateToken();

        assertTrue(memory.getHistory(
                id, wrongToken
        ).isEmpty());

        assertFalse(memory.saveExchange(
                id, wrongToken, "Hello", "Hi"
        ));

        assertFalse(memory.deleteSession(
                id, wrongToken
        ));

        assertTrue(memory.getHistory(
                id, token
        ).isPresent());
    }

    @Test
    void shouldRejectMalformedToken() {

        assertTrue(memory.getHistory(
                id, "invalid-token"
        ).isEmpty());

        assertFalse(memory.saveExchange(
                id, "invalid-token", "Hello", "Hi"
        ));
    }

    @Test
    void shouldRejectExpiredSession() {

        jdbcTemplate.update("""
                UPDATE conversations
                SET created_at = CURRENT_TIMESTAMP - INTERVAL '2 hours',
                    expires_at = CURRENT_TIMESTAMP - INTERVAL '1 hour'
                WHERE id = ?
                """, id);

        assertTrue(memory.getHistory(id, token).isEmpty());

        assertFalse(memory.saveExchange(
                id, token, "Hello", "Hi"
        ));
    }

    @Test
    void shouldDeleteSessionAndHistory() {

        memory.saveExchange(id, token, "Hello", "Hi");

        assertTrue(memory.deleteSession(id, token));

        assertTrue(memory.getHistory(id, token).isEmpty());

        assertFalse(memory.deleteSession(id, token));

        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM conversation_messages
                WHERE conversation_id = ?
                """, Integer.class, id);

        assertEquals(0, count);
    }

    @Test
    void shouldRedactTokenFromSessionString() {

        assertFalse(session.toString().contains(token));
        assertTrue(session.toString().contains("REDACTED"));
    }
}
