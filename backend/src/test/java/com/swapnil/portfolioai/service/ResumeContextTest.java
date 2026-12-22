package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.SearchResult;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.Message;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ResumeContextTest {
    @Test void includesLowScoringEducationAndProjectsInOrder() throws Exception {
        var search = mock(SemanticSearchService.class);
        var ai = mock(AiGenerationService.class);
        var rag = new RagService(search, ai, new ByteArrayResource(
                "Only facts.".getBytes(StandardCharsets.UTF_8)), "Unknown");
        rag.setResumeMode(true);
        var id = UUID.randomUUID();
        when(search.resumeContext(anyString())).thenReturn(List.of(
                new SearchResult(id, "profile.md", 0, "Projects: Calendar", .67),
                new SearchResult(id, "profile.md", 1, "Education CGPA: 7.82/10", .41)));
        when(ai.generate(any(Message[].class))).thenReturn("7.82/10", "[[NO_EVIDENCE]]");
        var result = rag.chat("cgpa");
        assertEquals(2, result.sources().size());
        assertEquals(.41, result.sources().get(1).similarity(), .001);
        verify(ai).generate(any(Message.class), argThat((Message m) ->
                m.getText().contains("Projects: Calendar") && m.getText().contains("CGPA: 7.82/10")
                && m.getText().indexOf("Projects: Calendar") < m.getText().indexOf("CGPA: 7.82/10")));
        var missing = rag.chat("What is the salary?");
        assertEquals("Unknown", missing.reply());
        assertTrue(missing.sources().isEmpty());
        verify(search, never()).search(anyString());
    }

    @Test void resumeQueryIsScopedAndKeepsLowScores() {
        var jdbc = mock(JdbcTemplate.class);
        var model = mock(EmbeddingService.class);
        var service = new SemanticSearchService(jdbc, model, "example", 5, .60);
        float[] v = new float[768];
        v[0] = 1;
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq("example"))).thenReturn(true);
        when(model.embed("cgpa")).thenReturn(v);
        service.resumeContext("cgpa");
        verify(jdbc).query(argThat((String sql) -> sql.contains("d.source = 'profile.md'")
                && sql.contains("ORDER BY c.chunk_index") && !sql.contains(">=")),
                org.mockito.ArgumentMatchers.<RowMapper<SearchResult>>any(), anyString(), eq("example"),
                eq(SemanticSearchService.MAX_PROFILE_CHUNKS + 1));
    }

    @Test void unpublishedProfileAvoidsProviderCalls() throws Exception {
        var jdbc = mock(JdbcTemplate.class);
        var model = mock(EmbeddingService.class);
        var ai = mock(AiGenerationService.class);
        var search = new SemanticSearchService(jdbc, model, "example", 5, .60);
        var rag = new RagService(search, ai, new ByteArrayResource(
                "Only facts.".getBytes(StandardCharsets.UTF_8)), "Unknown");
        rag.setResumeMode(true);
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq("example"))).thenReturn(false);
        assertEquals("Unknown", rag.chat("What projects?").reply());
        verifyNoInteractions(model, ai);
    }
}
