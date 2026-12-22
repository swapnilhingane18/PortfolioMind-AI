package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.DocumentChunk;
import com.swapnil.portfolioai.dto.SearchResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Run with the existing disposable pgvector checks. No Gemini calls.
@SpringBootTest(properties = {
        "spring.flyway.enabled=false", "ingest.enabled=false",
        "KNOWLEDGE_SYNC_ENABLED=false", "MEMORY_CLEANUP_ENABLED=false"
})
@EnabledIfSystemProperty(named = "liveConversation", matches = "true")
@Transactional
class SemanticSearchDatabaseTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired VectorStorageService storage;
    private final EmbeddingService embeddings = mock(EmbeddingService.class);
    private SemanticSearchService search;

    @BeforeEach
    void isolate() {
        jdbc.execute("CREATE TEMP TABLE documents (LIKE public.documents INCLUDING ALL) ON COMMIT DROP");
        jdbc.execute("CREATE TEMP TABLE document_chunks (LIKE public.document_chunks INCLUDING ALL) ON COMMIT DROP");
        search = new SemanticSearchService(jdbc, embeddings, "test", 2, .60);
    }

    private float[] vector(int first, int second) {
        float[] values = new float[768];
        values[0] = first;
        values[1] = second;
        return values;
    }

    private void index(String source, String model, List<String> passages, List<float[]> vectors) {
        var chunks = IntStream.range(0, passages.size())
                .mapToObj(i -> new DocumentChunk(source + "#" + i, source, i, passages.get(i)))
                .toList();
        storage.storeDocument(source, source, "md", "a".repeat(64), chunks, vectors, model);
    }

    @Test
    void ranksMatchingModelAndRejectsUnsupportedQueries() {
        index("projects.md", "test", List.of("Spring Boot", "Java", "Music"),
                List.of(vector(4, 3), vector(1, 0), vector(0, 1)));
        index("old.md", "old-model", List.of("Stale fact"), List.of(vector(1, 0)));
        when(embeddings.embed("Skills")).thenReturn(vector(1, 0));
        when(embeddings.embed("Salary")).thenReturn(vector(-1, 0));
        var results = search.search("Skills");
        assertEquals(List.of("Java", "Spring Boot"), results.stream().map(SearchResult::content).toList());
        assertEquals(.8, results.getLast().similarity(), .0001);
        assertTrue(search.search("Salary").isEmpty());
    }

    @Test
    void profileKeepsLateLowScoringFieldsAndExcludesOtherDocuments() {
        index("other.md", "test", List.of("Unrelated grade"), List.of(vector(1, 0)));
        assertTrue(search.resumeContext("cgpa").isEmpty());
        verifyNoInteractions(embeddings);
        var passages = IntStream.range(0, 59)
                .mapToObj(i -> i == 58 ? "Education CGPA 7.82/10" : "Project " + i)
                .toList();
        index("profile.md", "test", passages, passages.stream().map(s -> vector(0, 1)).toList());
        when(embeddings.embed("cgpa")).thenReturn(vector(1, 0));
        var results = search.resumeContext("cgpa");
        assertEquals(passages, results.stream().map(SearchResult::content).toList());
        assertEquals(0, results.getLast().similarity(), .0001);
    }
}
