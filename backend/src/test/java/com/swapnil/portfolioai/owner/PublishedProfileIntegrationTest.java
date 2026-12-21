package com.swapnil.portfolioai.owner;

import com.swapnil.portfolioai.dto.WidgetSettings;
import com.swapnil.portfolioai.service.DocumentIngestionService;
import com.swapnil.portfolioai.service.EmbeddingService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Use a disposable migrated resume_ai database. Shadow all modified tables until rollback.
@SpringBootTest(properties = {"ingest.enabled=false", "KNOWLEDGE_SYNC_ENABLED=false",
        "MEMORY_CLEANUP_ENABLED=false", "chatbot.chunking.size=3", "chatbot.chunking.overlap=1"})
@EnabledIfSystemProperty(named = "liveProfile", matches = "true")
@Transactional
class PublishedProfileIntegrationTest {
    @Autowired ProfileReader profiles;
    @Autowired JdbcTemplate jdbc;
    @Autowired DocumentIngestionService ingestion;
    @MockitoBean EmbeddingService embeddings;
    private final WidgetSettings settings = new WidgetSettings("Ada", "auto", "#000099", "Hello!");

    @BeforeEach void isolate() {
        for (String table : List.of("documents", "document_chunks", "conversations")) {
            jdbc.execute("CREATE TEMP TABLE " + table + " (LIKE public." + table + " INCLUDING ALL) ON COMMIT DROP");
        }
        float[] vector = new float[768];
        vector[0] = 1;
        when(embeddings.embedBatch(anyList())).thenAnswer(call -> {
            List<String> input = call.getArgument(0);
            return input.stream().map(text -> vector).toList();
        });
    }

    @Test void savesExactTextAndUpdatesBrandingWithoutEmbeddingOrExpiringChats() {
        assertEquals("", profiles.editor().get("text"));
        String text = "Java developer\n\nSkills   Spring Boot";
        assertEquals("INSERTED", ingestion.publishResume(text, settings).status());
        assertEquals(text, profiles.editor().get("text"));
        jdbc.update("""
                INSERT INTO conversations(owner_token_hash, expires_at)
                VALUES (repeat('a',64), now() + interval '1 day')
                """);
        var updated = new WidgetSettings("Ada & Co", "dark", "#ccffee", "Ask me");
        assertEquals("SKIPPED", ingestion.publishResume(text, updated).status());
        assertEquals(updated, profiles.settings());
        verify(embeddings, times(1)).embedBatch(anyList());
        assertEquals(1, activeChats());
        assertEquals("UPDATED", ingestion.publishResume("Updated text", updated).status());
        assertEquals("Updated text", profiles.editor().get("text"));
        assertEquals(0, activeChats());
        doThrow(new IllegalStateException("offline")).when(embeddings).embedBatch(anyList());
        assertThrows(IllegalStateException.class, () -> ingestion.publishResume("Different", settings));
        assertEquals("Updated text", profiles.editor().get("text"));
        assertEquals(updated, profiles.settings());
    }

    private int activeChats() {
        return jdbc.queryForObject("SELECT count(*) FROM conversations WHERE expires_at > clock_timestamp()", Integer.class);
    }

    @Test void restoresOlderOverlappingChunksWithoutRewritingTheIndex() {
        ingestion.publishResume("one two three\nfour five six", settings);
        jdbc.update("UPDATE documents SET profile_text = NULL, widget_name = NULL");
        var profile = profiles.editor();
        assertEquals(true, profile.get("reconstructed"));
        assertEquals("one two three four five six", profile.get("text"));
        assertNull(jdbc.queryForObject("SELECT profile_text FROM documents", String.class));
        jdbc.update("UPDATE documents SET source = 'another.md'");
        assertThrows(IllegalStateException.class, profiles::editor);
        assertThrows(IllegalStateException.class, () -> ingestion.publishResume("New text", settings));
        verify(embeddings, times(1)).embedBatch(anyList());
    }
}
