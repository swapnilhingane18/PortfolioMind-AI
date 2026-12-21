package com.swapnil.portfolioai.owner;

import com.swapnil.portfolioai.dto.DocumentChunk;
import com.swapnil.portfolioai.dto.WidgetSettings;
import com.swapnil.portfolioai.repository.DocumentRepository;
import com.swapnil.portfolioai.service.*;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ResumeIngestionTest {
    @Test void failedEmbeddingNeverReplacesTheIndex() {
        var chunks = mock(DocumentChunkingService.class);
        var embeddings = mock(EmbeddingService.class);
        var storage = mock(VectorStorageService.class);
        var docs = mock(DocumentRepository.class);
        var service = new DocumentIngestionService(mock(DocumentLoaderService.class),
                chunks, embeddings, storage, docs, mock(JdbcTemplate.class), "model", ".");
        var chunk = mock(DocumentChunk.class);
        when(chunk.content()).thenReturn("Java");
        when(chunks.chunkDocument("profile.md", "Java")).thenReturn(List.of(chunk));
        when(docs.findBySource("profile.md")).thenReturn(Optional.empty());
        var settings = new WidgetSettings("Demo", "auto", "#4477aa", "Ask me");
        when(embeddings.embedBatch(List.of("Java"))).thenThrow(new IllegalStateException("offline"));
        assertThrows(IllegalStateException.class, () -> service.publishResume("Java", settings));
        verifyNoInteractions(storage);
        var vectors = List.of(new float[768]);
        doReturn(vectors).when(embeddings).embedBatch(List.of("Java"));
        UUID id = UUID.randomUUID();
        when(storage.replaceResume(anyString(), eq(List.of(chunk)), eq(vectors), eq("model"),
                eq("Java"), eq(settings))).thenReturn(id);
        assertEquals(id, service.publishResume("Java", settings).documentId());
    }
}
