package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.ConversationMessage;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ContextualQueryServiceTest {

    private final ContextualQueryService service =
            new ContextualQueryService();

    private ConversationMessage message(
            long id, String role, String content) {

        return new ConversationMessage(
                id, role, content, OffsetDateTime.now()
        );
    }

    private List<ConversationMessage> history() {

        return List.of(
                message(1, "USER",
                        "What projects has Alex developed?"),
                message(2, "ASSISTANT",
                        "Inventory Management System and AI Portfolio Assistant.")
        );
    }

    @Test
    void shouldPreserveStandaloneQuestion() {

        String question = "What is Spring Boot?";

        assertEquals(
                question,
                service.buildQuery(question, history())
        );
    }

    @Test
    void shouldHandleEmptyHistory() {

        assertEquals(
                "Tell me more",
                service.buildQuery("Tell me more", List.of())
        );
    }

    @Test
    void shouldHandleNullHistory() {

        assertEquals(
                "What about his education?",
                service.buildQuery(
                        "What about his education?", null)
        );
    }

    @Test
    void shouldDetectPronounBasedFollowUp() {

        assertTrue(service.isFollowUp(
                "What are his technical skills?"));

        assertTrue(service.isFollowUp(
                "Where did he study?"));

        assertTrue(service.isFollowUp(
                "Explain those projects."));
    }

    @Test
    void shouldDetectReferenceBasedFollowUp() {

        assertTrue(service.isFollowUp(
                "Explain the first one"));

        assertTrue(service.isFollowUp(
                "Tell me more"));

        assertTrue(service.isFollowUp(
                "Which one uses Java?"));
    }

    @Test
    void shouldIgnoreCase() {

        assertTrue(service.isFollowUp(
                "TELL ME MORE"));
    }

    @Test
    void shouldEnrichFollowUpQuestion() {

        String result = service.buildQuery(
                "Explain the first one",
                history()
        );

        assertTrue(result.contains(
                "Inventory Management System"));

        assertTrue(result.contains(
                "What projects has Alex developed?"));

        assertTrue(result.startsWith(
                "Explain the first one"));
    }

    @Test
    void shouldMaintainContextOrder() {

        String result = service.buildQuery(
                "Tell me more", history()
        );

        assertTrue(result.indexOf("What projects")
                < result.indexOf("Inventory Management"));
    }

    @Test
    void shouldUseOnlyLatestFourMessages() {

        var messages = List.of(
                message(1, "USER", "OldQuestion"),
                message(2, "ASSISTANT", "OldAnswer"),
                message(3, "USER", "RecentQuestionA"),
                message(4, "ASSISTANT", "RecentAnswerA"),
                message(5, "USER", "RecentQuestionB"),
                message(6, "ASSISTANT", "RecentAnswerB")
        );

        String result = service.buildQuery(
                "Tell me more", messages
        );

        assertFalse(result.contains("OldQuestion"));
        assertFalse(result.contains("OldAnswer"));

        assertTrue(result.contains("RecentQuestionA"));
        assertTrue(result.contains("RecentAnswerA"));
        assertTrue(result.contains("RecentQuestionB"));
        assertTrue(result.contains("RecentAnswerB"));
    }

    @Test
    void shouldLimitHistoricalContextLength() {

        var messages = List.of(
                message(1, "ASSISTANT", "A".repeat(5000))
        );

        String result = service.buildQuery(
                "Tell me more", messages
        );

        String prefix =
                "Tell me more\nPrevious conversation:\n";

        assertTrue(result.startsWith(prefix));

        assertTrue(
                result.substring(prefix.length()).length()
                        <= 1200
        );
    }

    @Test
    void keepsEmojiIntactWhenTruncatingLongTurns() {
        String text = "A".repeat(1198) + "🚀";
        String result = service.buildQuery("Tell me more", List.of(message(1, "USER", text)));
        assertTrue(result.endsWith("A"));
    }

    @Test
    void shouldRejectBlankQuestion() {

        assertThrows(IllegalArgumentException.class,
                () -> service.buildQuery("   ", history()));
    }

    @Test
    void shouldRejectNullQuestion() {

        assertThrows(IllegalArgumentException.class,
                () -> service.buildQuery(null, history()));
    }

    @Test
    void shouldAvoidPartialWordMatches() {

        assertFalse(service.isFollowUp(
                "What is Hibernate?"));

        assertFalse(service.isFollowUp(
                "Explain inheritance."));
    }

    @Test
    void shouldIgnoreBlankHistoricalContent() {

        var messages = List.of(
                message(1, "ASSISTANT", "   ")
        );

        assertEquals(
                "Tell me more",
                service.buildQuery("Tell me more", messages)
        );
    }
}
