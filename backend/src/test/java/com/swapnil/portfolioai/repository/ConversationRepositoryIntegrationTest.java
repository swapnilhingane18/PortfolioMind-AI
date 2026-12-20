package com.swapnil.portfolioai.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "ingest.enabled=false",
        "spring.flyway.enabled=false"
})
@Transactional
@EnabledIfSystemProperty(
        named = "liveConversation",
        matches = "true"
)
class ConversationRepositoryIntegrationTest {

    @Autowired
    private ConversationRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String OWNER_A = "a".repeat(64);
    private static final String OWNER_B = "b".repeat(64);

    @Test
    void shouldCreateConversation() {

        UUID id = repository.createConversation(OWNER_A, 24);

        assertNotNull(id);
        assertTrue(repository.isActiveConversation(id, OWNER_A));
    }

    @Test
    void shouldRejectDifferentOwner() {

        UUID id = repository.createConversation(OWNER_A, 24);

        assertFalse(repository.isActiveConversation(id, OWNER_B));
    }

    @Test
    void shouldRejectUnknownConversation() {

        assertFalse(repository.isActiveConversation(
                UUID.randomUUID(), OWNER_A
        ));
    }

    @Test
    void shouldRejectExpiredConversation() {

        UUID id = repository.createConversation(OWNER_A, 24);

        jdbcTemplate.update("""
                UPDATE conversations
                SET created_at = CURRENT_TIMESTAMP - INTERVAL '2 hours',
                    expires_at = CURRENT_TIMESTAMP - INTERVAL '1 hour'
                WHERE id = ?
                """, id);

        assertFalse(repository.isActiveConversation(id, OWNER_A));
    }

    @Test
    void shouldDeleteOwnedConversation() {

        UUID id = repository.createConversation(OWNER_A, 24);

        assertTrue(repository.deleteConversation(id, OWNER_A));

        assertFalse(repository.isActiveConversation(id, OWNER_A));
    }

    @Test
    void shouldPreventUnauthorizedDeletion() {

        UUID id = repository.createConversation(OWNER_A, 24);

        assertFalse(repository.deleteConversation(id, OWNER_B));

        assertTrue(repository.isActiveConversation(id, OWNER_A));
    }

    @Test
    void shouldRejectInvalidOwnerHash() {

        assertThrows(IllegalArgumentException.class,
                () -> repository.createConversation(
                        "invalid-hash", 24
                ));
    }

    @Test
    void shouldRejectInvalidExpiry() {

        assertThrows(IllegalArgumentException.class,
                () -> repository.createConversation(OWNER_A, 0));
    }

    @Test
    void shouldRejectNullConversationId() {

        assertThrows(IllegalArgumentException.class,
                () -> repository.isActiveConversation(
                        null, OWNER_A
                ));
    }

    @Test
    void shouldCascadeDeleteMessages() {

        UUID id = repository.createConversation(OWNER_A, 24);

        jdbcTemplate.update("""
                INSERT INTO conversation_messages (
                    conversation_id, role, content
                )
                VALUES (?, 'USER', 'Hello')
                """, id);

        assertTrue(repository.deleteConversation(id, OWNER_A));

        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM conversation_messages
                WHERE conversation_id = ?
                """, Integer.class, id);

        assertEquals(0, count);
    }
}
