package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.RagResponse;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConversationChatServiceTest {
    private final ConversationMemoryService memory = mock(ConversationMemoryService.class);
    private final RagService rag = mock(RagService.class);
    private final ConversationChatService chat = new ConversationChatService(
            memory, new ContextualQueryService(), rag);
    private final UUID id = UUID.randomUUID();

    @Test
    void invalidSessionNeverReachesRetrieval() {
        when(memory.getHistory(id, "invalid")).thenReturn(Optional.empty());
        assertTrue(chat.chat(id, "invalid", "Skills?").isEmpty());
        verifyNoInteractions(rag);
    }

    @Test
    void expiredOrReplacedSessionDoesNotReceiveInFlightAnswer() {
        when(memory.getHistory(id, "token")).thenReturn(Optional.of(List.of()));
        when(rag.answer("Skills?", "Skills?", "")).thenReturn(new RagResponse("Old skills", List.of()));
        when(memory.saveExchange(id, "token", "Skills?", "Old skills")).thenReturn(false);
        assertTrue(chat.chat(id, "token", "Skills?").isEmpty());
        verify(memory).saveExchange(id, "token", "Skills?", "Old skills");
    }

    @Test
    void providerFailureDoesNotPersistAPartialTurn() {
        when(memory.getHistory(id, "token")).thenReturn(Optional.of(List.of()));
        when(rag.answer("Skills?", "Skills?", "")).thenThrow(new IllegalStateException("offline"));
        assertThrows(IllegalStateException.class, () -> chat.chat(id, "token", "Skills?"));
        verify(memory, never()).saveExchange(any(), any(), any(), any());
    }
}
