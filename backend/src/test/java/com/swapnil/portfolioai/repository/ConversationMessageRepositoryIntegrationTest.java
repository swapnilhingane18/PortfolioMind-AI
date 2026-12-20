package com.swapnil.portfolioai.repository;

import com.swapnil.portfolioai.dto.ConversationMessage;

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
        "spring.flyway.enabled=false"
})
@Transactional
@EnabledIfSystemProperty(
        named = "liveConversation",
        matches = "true"
)
class ConversationMessageRepositoryIntegrationTest {

    @Autowired
    private ConversationRepository conversations;

    @Autowired
    private ConversationMessageRepository messages;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String OWNER_A = "a".repeat(64);
    private static final String OWNER_B = "b".repeat(64);

    private UUID conversationId;

    @BeforeEach
    void setUp() {

        conversationId = conversations.createConversation(
                OWNER_A, 24
        );
    }

    @Test
    void shouldSaveCompleteExchange() {

        assertTrue(messages.saveExchange(
                conversationId,
                OWNER_A,
                "What is Java?",
                "Java is a programming language."
        ));

        List<ConversationMessage> history =
                messages.getRecentMessages(
                        conversationId, OWNER_A, 10
                );

        assertEquals(2, history.size());

        assertEquals("USER", history.get(0).role());
        assertEquals("ASSISTANT", history.get(1).role());

        assertEquals("What is Java?", history.get(0).content());

        assertEquals(
                "Java is a programming language.",
                history.get(1).content()
        );

        assertNotNull(history.get(0).createdAt());
    }

    @Test
    void shouldReturnEmptyHistoryInitially() {

        assertTrue(messages.getRecentMessages(
                conversationId, OWNER_A, 10
        ).isEmpty());
    }

    @Test
    void shouldMaintainChronologicalOrder() {

        messages.saveExchange(
                conversationId, OWNER_A, "Q1", "A1");

        messages.saveExchange(
                conversationId, OWNER_A, "Q2", "A2");

        var history = messages.getRecentMessages(
                conversationId, OWNER_A, 10
        );

        assertEquals(
                List.of("Q1", "A1", "Q2", "A2"),
                history.stream()
                        .map(ConversationMessage::content)
                        .toList()
        );
    }

    @Test
    void shouldApplySlidingWindow() {

        for (int i = 1; i <= 10; i++) {

            messages.saveExchange(
                    conversationId,
                    OWNER_A,
                    "Q" + i,
                    "A" + i
            );
        }

        var history = messages.getRecentMessages(
                conversationId, OWNER_A, 4
        );

        assertEquals(4, history.size());

        assertEquals(
                List.of("Q9", "A9", "Q10", "A10"),
                history.stream()
                        .map(ConversationMessage::content)
                        .toList()
        );
    }

    @Test
    void shouldPreventUnauthorizedRead() {

        messages.saveExchange(
                conversationId, OWNER_A, "Hello", "Hi");

        assertTrue(messages.getRecentMessages(
                conversationId, OWNER_B, 10
        ).isEmpty());
    }

    @Test
    void shouldPreventUnauthorizedWrite() {

        assertFalse(messages.saveExchange(
                conversationId, OWNER_B, "Hello", "Hi"
        ));

        assertTrue(messages.getRecentMessages(
                conversationId, OWNER_A, 10
        ).isEmpty());
    }

    @Test
    void shouldRejectExpiredConversation() {

        messages.saveExchange(
                conversationId, OWNER_A, "Hello", "Hi");

        jdbcTemplate.update("""
                UPDATE conversations
                SET created_at = CURRENT_TIMESTAMP - INTERVAL '2 hours',
                    expires_at = CURRENT_TIMESTAMP - INTERVAL '1 hour'
                WHERE id = ?
                """, conversationId);

        assertFalse(messages.saveExchange(
                conversationId, OWNER_A, "Q2", "A2"
        ));

        assertTrue(messages.getRecentMessages(
                conversationId, OWNER_A, 10
        ).isEmpty());
    }

    @Test
    void shouldRejectBlankQuestion() {

        assertThrows(IllegalArgumentException.class,
                () -> messages.saveExchange(
                        conversationId, OWNER_A, "   ", "Answer"
                ));
    }

    @Test
    void shouldRejectBlankAnswer() {

        assertThrows(IllegalArgumentException.class,
                () -> messages.saveExchange(
                        conversationId, OWNER_A, "Question", "   "
                ));
    }

    @Test
    void shouldRejectInvalidMessageLimit() {

        assertThrows(IllegalArgumentException.class,
                () -> messages.getRecentMessages(
                        conversationId, OWNER_A, 0
                ));

        assertThrows(IllegalArgumentException.class,
                () -> messages.getRecentMessages(
                        conversationId, OWNER_A, 101
                ));
    }

    @Test
    void shouldIsolateDifferentConversations() {

        UUID secondId = conversations.createConversation(
                OWNER_A, 24
        );

        messages.saveExchange(
                conversationId, OWNER_A, "Q1", "A1");

        messages.saveExchange(
                secondId, OWNER_A, "Q2", "A2");

        var history = messages.getRecentMessages(
                conversationId, OWNER_A, 10
        );

        assertEquals(2, history.size());
        assertEquals("Q1", history.get(0).content());
        assertEquals("A1", history.get(1).content());
    }

    @Test
    void shouldRejectUnknownConversation() {

        assertFalse(messages.saveExchange(
                UUID.randomUUID(), OWNER_A, "Hello", "Hi"
        ));
    }
}
